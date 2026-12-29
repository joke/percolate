# Design

## Context

See `proposal.md` for the motivation. These facts of the code shape the design:

- The engine asks strategies at four places: `GoalSearch` and `NamedCalls` (`rules`), `Shapes` (`shapes`), `SourceReads` (`reads`, `properties`). `StrategyGuard` and `OptionCheck` get only the list of `ExpansionStrategy`.
- `ProcessorModule` already has five `ServiceLoader` calls, one for each service.
- The 33 strategies are 11 conversions, 6 constructions, 3 accessors and 13 strategies for rules of other kinds. No class has two questions.
- Only `PrimitiveWrapperConversion` and `LocalTemporalConversion` use the base class `Conversion`, because it hides the source and the options.
- The snippet `Optional.ofNullable(x).map(v -> …).orElse(null)` exists three times: in `Accessor`, in `SourceReads` and in `PresentValue`. The one in `SourceReads` has the fixed name `present`. A probe showed that `map(@Nullable Optional<In> present)` with the source `present.name` gives code that does not compile.
- `Answer` is an abstract class with a constructor that only the package can use. So Java 11 has no sealed types here, but nobody can add an answer.
- Four stages call readers: `DiscoverMappingsStage` (method and type), `RefuseIgnoredDeclarationsStage` and `SharedSignatures`.

## Goals / Non-Goals

**Goals:**

- One principle for the SPI: an extension answers one question with facts and code, and the engine asks and decides.
- A wrong combination does not compile, where Java 11 permits this.
- The engine still knows no extension by its name.

**Non-Goals:**

- To change `Goal`, `Rule`, `Premise` or the interfaces for generated code.
- To change which mapping percolate selects.
- To move decisions from the strategies into the engine. `AuthorMethods` and `FormChoice` stay where they are for now.

## Decisions

> **Warning: D1 is a shift in the architecture.** The specs say today that one interface asks all questions of a strategy. This was a decision of an earlier change. The user agreed to replace it on 2026-12-29. One `ServiceLoader` call stays, and it now also finds containers, text forms and readers. The other principles stay: strategies are myopic, a conversion is never a stage of the processor, and the engine selects.

### D1: One interface for each role, with a common supertype

```mermaid
classDiagram
    class Extension {
        options() Stream~CompilerOption~
    }
    class Conversion { conversions(goal, ctx) }
    class Construction { constructions(target, ctx)  unavailable(target, ctx) }
    class Accessor { accessors(parent, segment, ctx)  segments(parent, ctx) }
    class Container { typeName() }
    class TextForm { matches  literal  toText  fromText }
    class DirectiveReader { readMethod(method, sink)  readMapper(type, sink) }
    class RuleStrategy { rules(goal, ctx) }
    Extension <|-- Conversion
    Extension <|-- Construction
    Extension <|-- Accessor
    Extension <|-- Container
    Container <|-- Sequence
    Container <|-- Presence
    Extension <|-- TextForm
    Extension <|-- DirectiveReader
    Extension <|-- RuleStrategy
```

`Extension` is the only service. A role is no service, so nobody registers a class for a role:

```java
@AutoService(Extension.class)
public final class MoneyText implements TextForm { … }
```

```mermaid
flowchart LR
    S[one ServiceLoader call] --> E["List&lt;Extension&gt;, sorted by class name"]
    E --> R{interfaces of the instance}
    R --> C["List&lt;Conversion&gt;"]
    R --> A["List&lt;Accessor&gt;"]
    R --> O["one list for each other role"]
    R -->|no role| X[error with the class]
    E --> G[guard and options]
```

One new component of the processor, `Extensions`, loads the instances and gives the list of each role. The question for the role is `instanceof`, at this one place. `ProcessorModule` provides the lists, so each consumer still asks for the role that it needs.

The engine asks `Conversion` and `RuleStrategy` for the same thing, an answer to a goal. A new component `Answers` hides the two roles from `GoalSearch` and `NamedCalls`. It gives each answer with the class of its extension.

*Alternative:* keep `ExpansionStrategy` and add better base classes. Rejected by the user: the wide interface and the invalid combinations stay.

*Alternative:* one service for each role. Rejected by the user on 2026-12-29. A class with two roles would need two registrations and would have two instances, an author could forget one role without a message, and the processor would load seven services. The price of the selected form: `@AutoService` does not check the role, and a service file does not show it. The error for a class without a role replaces the check.

*Alternative:* roles that do not extend `Extension`, so that a class implements both. Rejected: each author would write one more interface, and `options()` and the guard apply to each role anyway.

*Not added:* a method for the initialization of an extension. No extension of percolate has state today. A constructor can load a table or a file, and both roles of a class can use it, because there is one instance.

An extension must not keep a type of the compiler between two questions, because it lives longer than a processing round. A repeated lookup of a type is a matter for `ResolveCtx`, and not for each extension.

### D2: Names that do not conflict

- A question has the name of its answer, in the plural: `conversions`, `constructions`, `accessors`, `segments`, `rules`.
- `matches(type, ctx)` had the same signature in `Container` and `TextForm`, so one method would have answered for both. It stays only in `TextForm`.
- No role has a nested type. Two inherited types with the name `Step` would make the simple name ambiguous. So the step of a conversion is the top-level class `ConversionStep`, and `Accessor.Step` is removed in favour of `Read`.
- `Sequence` and `Presence` exclude each other. Java 11 cannot express this, so percolate checks it at the start (D7).

A test class implements all roles that can be combined. A conflict of the signatures or of nested types then stops the compilation of the tests. It does not find two methods with one signature and two meanings, so this rule also stands in the Javadoc of `Extension`.

### D3: A conversion gives a `ConversionStep`

```mermaid
classDiagram
    Answer <|-- Rule
    Answer <|-- ConversionAnswer
    ConversionAnswer <|-- ConversionStep
    ConversionAnswer <|-- Refusal
    ConversionAnswer <|-- Decline
    class ConversionAnswer { <<package constructor>> }
```

`Conversion.conversions` gives `Stream<? extends ConversionAnswer>`. `ConversionStep.match` gives a `Rule` of the kind `CONVERT` to its consumer, so the engine handles it without a new case. A `Rule` is no `ConversionAnswer`, so a conversion with a wrong kind does not compile.

A step has one of three inputs, which are all that the 11 conversions use:

| Factory | Input | Used by |
|---|---|---|
| `from(type, label, code)` | a value of `type`, which percolate makes from the source | numbers, primitives, date and time |
| `ofSource(type, label, code)` | the source as it is | texts, enums |
| `constant(label, code)` | none | constants, `LiteralValue` of the manual |

Each factory makes its input non-null, which each conversion does itself today. The weight is `Weights.STEP` by default. The other facts have a method each: the weight, the used options, the requested members, a warning, and that the step can throw. `EnumConversion` gives statements and not an expression, so `ofSource` also accepts a `BodyCodegen`.

*Alternative:* return a `Rule` and check its kind during the compilation of the mapper. Rejected: the author would find the error only with a mapper.

### D4: A container states its type name

`typeName()` replaces `matches` and `erasure`. It is the qualified name, or the constant `Container.ARRAY` for an array, which is the only container without a declaration. `ResolveCtx.containerOf` and `viewOf` do the comparison, as each container does today with `isType`. The comparison is the default method `ResolveCtx.isContainer`, because the built-in copies need it too. `declarationOf` gives the declaration for `viewOf`.

The service `NonNullContent` is removed. `ProcessorModule` derives the set of names for the nullness (the start check reads `typeName` and `acceptsNullElements` first, so that an exception names the class): each `Presence`, and each `Sequence` whose `acceptsNullElements()` is false. The set is equal for the containers of percolate: `Optional`, `Mono`, `Flux`.

`Presence.contentNullness()` is a different question: whether the code of `wrap` accepts `null`. It becomes `acceptsNull()`, so that it reads like `acceptsNullElements()`.

*Lost:* a module can no longer declare the content of a type that is no container. No module does this.

### D5: An accessor reads a present object

`Accessor` becomes an interface. `accessors` gets the type of a present parent and gives `Read` values. The code for an absent parent in the base class is removed, and so is the one in `SourceReads`.

The search then handles an absent parent as it handles each other absent value: it asks for a rule of the kind `PRESENT`.

```mermaid
flowchart LR
    P["parent: Optional&lt;In&gt;?"] --> Q{can it be absent?}
    Q -->|presence type| A["PRESENT: Optional&lt;In&gt;? to In?"]
    A --> B["PRESENT: In? to R?"]
    Q -->|nullable| B
    Q -->|no| R
    B --> R["Read: In to R"]
    R --> C[rest of the path]
```

- A presence type first becomes its nullable value, and only then the segment is read. One combined step `Optional<In>` to `R?` would be wrong if `R` is an `Optional` too: `PresentValue` then maps the contents of the two containers.
- The goal of such a step has no declarations and only ambient inputs. Its target is the type of the read, boxed and nullable.
- `RuleNode` keeps the accessor as its rule, with its label and its weight, and gets the present steps as an additional list. So the cost, the errors and the dump do not change. `PlanBuilder.read` puts the read into the body of the present steps.
- The engine already renders a read inside of the body of a `PRESENT` step, for example for a property of an object that can be absent. The variable gets its name there, so the fixed name `present` goes away.

**Result of task 1.1:** D5 works. The compile spec `AbsentParentSpec` runs a read after a nullable parent, a presence type and both, with a primitive result, an `Optional` result, a recursive getter, two targets on one path and a parameter with the name `present`. Each absent object gives `null`.

Decisions of the implementation:

- The value of a presence type that is not `null` is read with `Presence.valueOrNull`, not with a rule. It is the code of the container, and a rule of the kind `PRESENT` gives the same code. A rule would differ for one case only: if the value is a presence type itself, the built-in rule flattens the two containers, and the read would then see an empty container and not `null`. So only a value that can be `null`, also a nullable container, asks for a rule.
- `RuleNode` gets a list of `Access` steps: the code of the read, the optional rule that guards it, and the type of the result. The new class `Accesses` makes them.
- From the rules of the kind `PRESENT` for such a goal, only the rules that map the source with a body for the present value count. Of these, the cheapest are used. Two with the same weight give two rules of the graph, so the usual error for an ambiguity applies. Refusals and declines for this goal are dropped.
- An accessor gets the type of its parent as `NON_NULL`.
- `SingleValue` has no user in percolate now. It stays in `spi`, because the change does not plan to remove it.

*Alternative:* the engine contains the snippet in one place. Rejected as the first choice, because the engine makes no choice about generated code.

### D6: A construction says why a type does not have its form

`constructions` gives `Shape` values as before. `Shape.refused` stays for a type that has the form but cannot be built with it. It blocks the forms with a higher order.

`unavailable(target, ctx)` is new, with an empty `Optional<String>` as the default. The engine calls it only for the text of an error, if no form applies. The four builders give the same text, so equal texts are reported one time, in the order of the class names. The engine keeps the facts of Java: an interface, an abstract class and an inner class. It no longer contains "it has no builder, it is no record".

*Alternative:* a `Decline` among the answers of `constructions`. Rejected: each form would make a text for each target, also without an error.

The four builders give `it has no builder`, the constructor gives `it is no record and has no accessible constructor`, and the setters give nothing. Equal texts appear one time, joined with `; `. If no extension gives a reason, the engine says `no form of construction applies to it`.

A class with a private constructor does not reach these texts: the error names the constructor that is not accessible, as before this change (see `member-access`). So the first scenario of the `target-construction` delta uses an enum. The plan first named such a class, which contradicted `member-access`.

### D7: The guard and the options apply to all extensions

- `StrategyGuard` becomes `ExtensionGuard` and gets `List<Extension>`. It takes the frame that is nearest to the exception, so a container is named before the strategy that calls it.
- The four calls of readers go through one component. It uses the guard and reports at the method, or at the mapper type for `readMapper`. After a failure, the processor stops the work for this mapper, because its declarations are incomplete. The component is `GuardedReaders`; it stops the stages with `MapperStopped`, which `Pipeline` catches.
- `OptionCheck` gets `List<Extension>`. It becomes the check at the start of the processor: it reads the options and the type names, and reports an exception with the class of the extension. It also reports a class without a role and a container of both kinds.
- The class is now `StartCheck`. If it reports an error, the processor has no step, so no mapper is generated. The type names of containers are read there from the task that adds `typeName()`.
- A constructor can throw too, now that it is the place for shared data. `Extensions` loads with `ServiceLoader.stream()`, so it knows the class before it creates the instance, and the check reports the failure. After an error of this check, percolate generates no mapper.

### D8: What each built-in class becomes

| Role | Classes |
|---|---|
| `Conversion` | `BigNumberConversion`, `PrimitiveWrapperConversion`, `WidenPrimitive`, `TextConversion`, `AbsoluteTemporalConversion`, `LocalTemporalConversion`, `InstantLocalDateTimeBridge`, `TemporalFormat`, `LegacyTemporalFormat`, `EnumConversion`, `ConstantValue` |
| `Construction` | `ConstructorCall`, `SetterAssembly`, `FluentBuilder`, `ProtobufBuilder`, `WithBuilder`, `SideLocatedBuilder` |
| `Accessor` | `GetterPathResolver`, `MethodPathResolver`, `FieldPathResolver` |
| `RuleStrategy` | `DirectAssign`, `ContainerCopy`, `MapMapping`, `SequenceMapping`, `ValueWrapping`, `MethodCallBridge`, `SubtypeDispatch`, `NullnessCrossing`, `PresentValue`, `CollectList`, `SingleOptional`, `BlockingFlux`, `BlockingMono` |

No built-in class gets two roles. Each of them describes one thing.

### Choices made during the implementation

- `Answers` gives the answers of the conversions first, then those of the strategies for rules. It does not sort them, because the order has no effect on the plan.
- `FormChoice.choose` is generic in the type of the answer, and gets a function for the refusal of two forms. A conversion and a rule strategy both use it, and Java cannot say that the type is a supertype of `Refusal`.
- The methods of `ConversionStep` are `weighing`, `asPartial`, `consuming`, `requesting` and `warning`. `ofSource` has one overload for an expression and one for statements. Thus an implicit lambda is ambiguous there, and an author writes the type of its parameter.
- The page for authors has two new compiled examples, `DurationSeconds` for a conversion and `FetchAccessor` for an accessor. They are registered on the test classpath of `strategies-builtin` only.
- The compile test for one class with two roles counts the reads of the table for each thread, because tests run in parallel.

### Choices made during the verification

- A stack trace names the class that declares a method. If the frame is in a superclass with a role, `ExtensionGuard` names each registered class that inherits from it, joined with `or`. A registered class wins over its heirs, and a nested class wins over the class that contains it.
- The texts of a refusal and of a warning are code of an extension, which percolate calls after the search. `RealisationDiagnosticsStage` and `ReportWarningsStage` call them behind the guard.
- `StartCheck` also guards the test of an option value, which is code of the extension that declares the option.
- `ProcessorModule` provides the lists of `Sequence` and `Presence` too, so that each role has its list. The engine asks only for the list of `Container`.

## Risks / Trade-offs

- [D5 does not work for a case that nobody sees now] → Task 1.1 tests it first, with a presence type, a nullable one, both, a primitive result, an `Optional` result and a recursive getter.
- [About 30 test files name the old types, and many more create a strategy] → The port keeps `ExpansionStrategy` until its last user is gone, so each commit compiles.
- [A class that is still registered for `Container`, `TextForm` or `DirectiveReader` compiles, but percolate no longer finds it, and nothing says so] → The migration page names this first. The methods of these three interfaces change only for containers and readers, so a text form is the case without a compile error.
- [An extension keeps a type in a field] → The manual and the Javadoc of `Extension` forbid it. percolate does not check it.
- [Names of lambda parameters in generated code change] → Only for an absent object in a path. The examples of the manual are generated again.
- [A third-party presence type gets a non-null content without a declaration] → This is the meaning of a presence type. An annotation at the type argument still wins.

## Migration Plan

1. Prove D5.
2. Add `Extension`, let the existing interfaces extend it, and change all registrations and the loading in one step. Add the new roles beside `ExpansionStrategy`, and let the engine ask both.
3. Port one role after the other, with its tests.
4. Remove `ExpansionStrategy`, `NonNullContent` and the base classes.
5. Write the manual and the migration page.

`Conversion` and `Accessor` change from a class to an interface, so step 2 for these two and their port are one commit each.
