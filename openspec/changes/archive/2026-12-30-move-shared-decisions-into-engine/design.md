# Design

## Context

See `proposal.md` for the reasons. This design is written for the code after `split-extension-roles` and `unify-code-contract`.

`Structure` takes the first of nine cases for a goal. A conversion is a rule of the kind `CONVERT`, and only the last case uses it (`ChainCase`). There, the engine already has the calls and the conversions that the strategies offer for the goal. An offer for a call states its result, its nullness and its argument.

A throw-away spike on 2026-12-29 (commit `fa646b3c`) tested D1 to D4:

| Check | Result |
|---|---|
| Compile tests of `processor`, `strategies-builtin`, `reactor`, `reactor-blocking` | 59, 2430, 161 and 82 tests, none failed, and no expected text was changed |
| An enum, a date and a boxed `int` beside a `@Nullable` method for the pair | compiled before; now the error says that the result can be `null` |
| An `int` for a `long` beside `@Nullable Long find(Object key)` | the same |
| A wrong `defaultValue`, and a `@Nullable` source without a default | the same error as before |

Not tested: the unit specs, which were removed for the spike, and D5.

## Goals / Non-Goals

**Goals:**

- A decision about more than one extension is in the engine, one time.
- A conversion of a third party has the same place as a built-in one.
- Only a reader reads an annotation of percolate, with the one exception that the proposal names.

**Non-Goals:**

- A way for a conversion to opt out of the rule for a pair.
- A different order of the cases, or a different weight.

## Decisions

### D1: A method for the pair excludes each conversion

> **Warning: this is a shift in the architecture.** Today a conversion decides that it is not offered beside a method of the author.

`ChainCase` removes the rules of the kind `CONVERT` if the offers for the goal contain a call of a method that

- the author wrote, so not one that percolate generates,
- takes the source, as Java accepts it, and
- returns the target type or its box.

The nullness is not compared. The calls stay: another method of the author can still be a step to the target.

```mermaid
flowchart TD
    A[offers of all strategies] --> B{an earlier case applies?}
    B -->|yes| C[that case]
    B -->|no| D{a method of the author for this pair?}
    D -->|yes| E[only calls]
    D -->|no| F[calls and conversions, the cheapest chain]
    E -->|none fits| G["error: its result can be null"]
```

- If the method fits, an earlier case calls it. So the rule has an effect only if the nullness of the method does not fit. This is why it cannot take a mapping away from a method that works.
- The engine reads this from the offered calls. It does not need `ResolveCtx.callableMethods()`, and a strategy for calls of a third party has the same effect.
- The error exists already: `ResultCheck` says why a call is not used. If the method excluded a conversion, the advice also names `@OnlyByName` (D6).

Decided during the implementation:

- A method of a used type with the types of the generated method does not count for the complete return value of this method. The delta of `mapping-structure` states this exception.
- "The offers for the goal" are the calls that the goal can use. A call that percolate refuses for this goal does not count: a method of a used type with the same types as the generated method. Else the requirement "A generated method does not delegate to its equal" of `conversion-goals` would fail for a pair with a conversion. Before this change, a text and a big number were not converted beside such a method. Now they are converted, as each other pair was before.

*Alternative:* a conversion states if it accepts a method beside it. Rejected: the default would be wrong for the extensions that forget it, and no conversion has a reason to win over the author.

*Alternative:* only a method whose parameter is the source type or its box counts. Rejected by the user: the rule stays strict, and the author hides a method that is too general (D6).

### D2: Percolate gives the one text form

```java
/** The form that describes the text of {@code type}, or empty. Percolate refuses the goal if it finds two. */
Optional<TextForm> textForm(TypeMirror type);
```

- With two forms, the call does not return. The engine throws an exception of its own, and the component that asks the strategies catches it. Its message is the text of the refusal. So it still names the forms if a different extension asks, such as an accessor, or if code asks that is rendered after the search. The error then says that this extension failed. It adds a `Refusal` to the goal that names both forms and the solution. A strategy gives nothing for this goal then.
- As each refusal, it is reported only if no other route exists. A method of the author still solves it.
- The component is the only caller of the strategies: for the search, for named methods, and for the read of an absent object. So the exception of a strategy never reaches the guard for extensions, which would report it as a defect of the extension.
- The position of the error for a `constant` or a `defaultValue` changes: it is the one of the mapping, and not of the text. The text of the author is not the problem, but the processor path.

In the processor, `TextForms` holds the forms. It gives the one form, and it says if a type has two, which D3 needs. `Answers` is the component that catches the exception. It reads all answers of one extension at once, because an extension can ask while percolate reads them.

*Alternative:* return an object with a form or a refusal. Rejected: an author can forget the refusal, and the example `LiteralValue` shows that this happens. Its error says today that the text is wrong.

*Alternative:* a callback that gets the form. Rejected: it has five parameters today, and each caller becomes harder to read.

*Alternative:* an error at the start of the processor. Not possible: a form says with code if it is for a type, and a type that no mapper uses must not cause an error.

### D3: Two text forms exclude a detour

If the source is a text and the target has two forms, `ChainCase` also removes each conversion that needs a value of a different type first. Else a `String` for an `int` would be parsed as a `byte` and then widened, and the error about the two forms would not appear.

- A conversion that reads the text itself stays, for example a date with a `format`.
- A method that returns the target stays too. A method that returns a narrower number no longer counts in this case. Today it does. This needs two forms for a primitive type on one processor path, so I accept it.

*Alternative:* the exception stays in `WidenPrimitive`. Rejected: a widening of a third party would need a copy of it, and `WidenPrimitive` would still search the methods of the author.

### D4: The engine explains an absent source

The two explanations of `NullnessCrossing` move to a class beside `ResultCheck`: the source can be absent, and a type argument has a different nullness. `NullnessCrossing` keeps only the rule for a `defaultValue`.

- The engine adds the explanation after it asked the strategies. It adds none if a strategy refused the goal, or if a rule of the kind `BUILD` uses an option of the goal. This is how the engine sees a `defaultValue` without knowing its name.
- As today, only a target that the author declared gets it.
- The class is `NullContradiction`. `ResultCheck.nullableTarget` is the one place for the advice that both give.
- The text can now appear without the built-in strategies.

*Alternative:* always add it. Rejected: a wrong `defaultValue` would get a second error that proposes a `defaultValue`.

### D5: A reader declares facts about each method that can be called

> **Warning: this is a shift in the architecture.** Today a reader sees only the methods of the mapper, and a strategy reads `@Ambient` at a method that it calls.

```java
public interface DirectiveReader extends Extension {
    void readMethod(ExecutableElement method, DirectiveSink sink);
    default void readMapper(TypeElement mapper, LevelSink sink) {}
    default void readCallable(ExecutableElement method, CallableSink sink) {}
}

public interface CallableSink {
    void scopeInput(VariableElement parameter, String name, Visibility visibility);
    void onlyByName();                       // D6
}

@Value public class CallParameter {          // MethodCandidate.getParameters()
    String name;
    TypeUse type;
    Optional<String> key;                    // the inherited value that it takes, or empty
}
```

```mermaid
flowchart LR
    R[DirectiveReader] -->|readMethod| M["abstract methods: declarations"]
    R -->|readCallable| P["each method that percolate generates or can call"]
    P --> I[scope inputs of the mapper method]
    P --> K["CallParameter.key"]
    K --> B[MethodCallBridge]
```

- `readCallable` has its own sink, as `readMapper` has. So a reader cannot declare a mapping for a method of a used type, and percolate does not have to ignore one. This was the open point of the proposal.
- `scopeInput` leaves `DirectiveSink`. The exception for it at a method with a body goes away, because `readMethod` now has only declarations of a mapping.
- Percolate asks the readers one time for each method, when it collects the methods that can be called. A reader that throws is reported with its class, as for each other call.
- Only a parameter with the visibility `INHERITED` gets a key. Each other parameter is mapped, as today.
- `SharedSignatures` compares the parameters of inherited declarations with the same question.
- The type of a `CallParameter` is a `TypeUse`, so `MethodCallBridge` no longer asks for the nullness of a parameter.
- The names stay neutral: no type or method of the SPI and of the engine is named after `@Ambient`.

`RecordingNullabilityResolver` moved to `internal.stages`, because the stages `discover` and `expand` both use it.

In the processor, `CallParameters` describes the parameters, and `MapperContext` keeps what the readers declare, so each method is asked one time. The class of each described method is recorded for the originating elements, as each other question about nullness is.

The delta of `callable-method-discovery` for the requirement about the source of nullness was forgotten, and was added during the archive.

*Alternative:* call `readMethod` also for methods of used types, and drop all but the scope inputs. Rejected: a class can be a mapper and a used type, so its `@Map` declarations and their errors would be read a second time and dropped.

*Alternative:* `ResolveCtx` answers which parameters are ambient. Rejected: the candidate already describes the method, and `narrow-type-seam` makes `ResolveCtx` smaller.

### D6: `@OnlyByName` hides a method from the search by types

```java
@Documented @Target(METHOD) @Retention(CLASS)
public @interface OnlyByName {}
```

```java
@OnlyByName
default @Nullable Long find(Object key) { ... }     // never used because of its types

@Map(target = "id", source = "key", using = "find")   // still possible
```

- The user decided that the rule of D1 stays strict, and that the author can hide a method.
- `CallableMethods.producing` leaves the method out, and `named` still gives it. All searches by types use `producing`, so the method is no step of a chain, no method for the pair, no part of an ambiguity, and it excludes no conversion. No strategy needs code for it.
- A `using` is a decision of the author, so it still calls the method. Without this, the author would have to choose between a `using` and a clean search.
- It applies to a method of the mapper with or without a body, and to a method of a used type. Percolate still generates the body of an abstract one. It is read at the declaration that is called, as `@Ambient` is, so an overriding method must repeat it.
- `@Reverse` still finds an abstract method with it. It takes declarations from this method and does not call it.
- A new reader in `strategies-builtin` declares it through `CallableSink.onlyByName()`. So the engine reads no annotation, and a third party can use an annotation of its own.
- Two supertypes that declare one method, one with and one without it, are an error, as for each other declaration.

Decided during the implementation:

- The error names the annotation only if a removed conversion had a route from the source. A goal is also offered conversions of other values, for example the unboxing of an `Integer` for an `int` with a `Customer` source. Without such a route, the method excluded nothing.
- The route can have more than one step, for example the unboxing and the widening of an `Integer` for a `long`, or a date through a hub. The search does not expand an excluded conversion. So `ExcludedRoutes` asks the extensions for the values that the conversion needs, and so on until it finds the source. A step is a conversion, or a call of a method that is not for the pair. It asks each type one time, and the depth limit of the search also ends it. It runs only if a method for the pair cannot be used.
- The advice is added to the refusal of the method. Its offer records that it excluded a conversion.

*Alternative:* the advice for each removed conversion. Rejected: it appears where the method excluded nothing, and two expected texts of the existing specs change.

*Alternative:* the advice only if a removed conversion takes the source itself. Rejected: it is missing for a chain.

*Alternative:* the method is hidden from `using` too. Rejected: a method that nothing can call needs no annotation, but a `private` one.

*Alternative:* the name `@Ignore`. Not possible: it exists, and it is about properties. `@Hidden` does not say that `using` still works.

*Alternative:* an attribute of `@Mapper` with the names of hidden methods, which would also work for a class of a library. Rejected for now: a method for the pair solves that case.

## Risks / Trade-offs

- [A mapper no longer compiles, because a used type has a general method such as `@Nullable Long find(Object key)`] → The error names the method. The author adds `@OnlyByName` to it. For a class of a library, the author adds a method for the pair, which always wins. The migration page shows both. This can already happen today for texts and big numbers.
- [An error text gets a different position or a second reason] → The specs for errors stay unchanged, apart from the position of D2.
- [An exception as an answer is unusual] → It stays inside of the engine. The Javadoc of `textForm` describes only the effect.
- [A third-party reader that uses `scopeInput` does not compile] → It moves the call to `readCallable`. The migration page shows it.
- [Readers are asked for each method of a used type] → Only two readers have code for it, and they look at annotations only.

## Migration Plan

1. D1 with the built-in strategies that had the check.
2. D2 and D3, then remove both helpers.
3. D4.
4. D5: first the readers, then the candidates, then `MethodCallBridge`.
5. D6, with the advice in the error of D1.

Each step is one commit, and all tests pass after each.
