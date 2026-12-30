# Design

## Context

See `proposal.md` for the reasons. This design is written for the code after `split-extension-roles`.

The old proposal asked for a spike, because the form of the contract was not proven. The spike was done on 2026-12-29 on commit `968ac04c`, before the roles were split. It changed all production code and was thrown away.

| Check | Result |
|---|---|
| Production code of `spi`, `processor`, `strategies-builtin`, `reactor`, `reactor-blocking` | compiles; about 800 lines fewer |
| Generated code of all 80 generated classes of the example and fixture sources in `strategies-builtin` and `reactor` | identical, byte for byte |
| Compile tests of `strategies-builtin`, `reactor`, `reactor-blocking`, `processor` | 2388, 157, 82 and 59 tests, none failed |
| The three errors of the proposal | failed before, compile now; no new warning with `-Xlint:cast,unchecked` |

Not proven by the spike:

- The unit specs. Many of them name the old types, and they were removed for the spike.
- The interaction with the result of `split-extension-roles`, such as `Access` and `ConversionStep`.
- The own names of a helper method (D5).

## Goals / Non-Goals

**Goals:**

- An author learns one type for generated code.
- A fact about an expression comes from the code that writes it, and not from a list in the engine.
- The generated code of a mapper that compiles today does not change.

**Non-Goals:**

- A model of Java code. The code of an extension stays a `CodeBlock`.
- A proof during the compilation of the extension that its code fits its premises.

## Decisions

### D1: One interface, one context, one body

> **Warning: this is a shift in the architecture.** Today the class of the code tells the engine how to render a step. After this change, the premises of the rule and the form of the code tell it.

```java
@FunctionalInterface
public interface Codegen {
    CodeBlock render(CodeContext code);

    default Form form() { return EXPRESSION; }          // D3
    default Codegen after(Codegen first) { … }          // D2

    static Codegen inferred(Codegen code) { … }
    static Codegen statements(Codegen code) { … }
}

public interface CodeContext {
    CodeBlock value();                                  // the only value
    CodeBlock value(String premise);
    Body body();                                        // the only body
    Body body(String premise);
    Body body(String premise, CodeBlock variable);      // the variable is read with this code
    CodeBlock member(String dedupKey);
    String newName(String hint);
    String newName(TypeMirror type);
    CodeBlock local(TypeMirror type, String name, CodeBlock value);
    SourceVersion sourceVersion();
    CodeContext with(CodeBlock value);                  // the same, with a different value()
}

public interface Body {
    CodeBlock lambda();                                 // "x -> …", complete
    boolean isIdentity();                               // gives its variable back, with the same Java type
    String variable();
    CodeBlock declarations();
    CodeBlock value();
}
```

How each old form is written:

| Old | New |
|---|---|
| `OperationCodegen` | `code -> CodeBlock.of("$L.trim()", code.value())` |
| `ScopeCodegen.weave(operand, var, body)` | `code -> CodeBlock.of("$L$Z.map($L)", code.value(), code.body().lambda())` |
| `ScopeCodegen.passingOn(isSame, …)` | `code.body().isIdentity() ? … : …` |
| `BodyCodegen` | `Codegen.statements(code -> …)` |
| `EntryCodegen.key(entry)`, `value(entry)`, `weave` | the code takes `newName("entry")`, and then asks for `body("key", CodeBlock.of("$N.getKey()", entry))` |
| `BranchCodegen` with `Branch` and `ScopeBody` | `Codegen.statements`, with one `body(name)` for each branch |
| `Branch.getCast()` | `code.local(type, body.variable(), CodeBlock.of("($T) $L", type, code.value()))` |

- A body has two uses, and the code selects one of them. `lambda()` is complete, with its variable and with a cast where the compiler needs one. `declarations()` and `value()` are for code that writes the block itself, such as an entry or an arm of a `switch`.
- `isIdentity()` compares the types itself. Today each of 7 callers does this and gives the result to `passingOn`.
- The engine renders a value or a body when the code asks for it, and keeps the result. So the order of the names follows the code, and a second question gives the same text.

*Alternative:* keep the five interfaces and give each one all abilities. Rejected: the author still has to find the correct one, and the `ClassCastException` stays.

*Alternative:* the code gets its premises as objects, and not by name. Rejected: it does not prove more. A `Premise` of a different rule compiles too.

### D2: A container and a text form give code

Each operation of a container or of a text form returns a `Codegen` and has no parameter for the value. An operation that is not always possible returns an `Optional<Codegen>`.

```java
public interface Sequence extends Container {
    String intermediate();
    default Codegen open() { return CodeContext::value; }
    default Optional<Codegen> read(TypeUse source, ResolveCtx ctx) { return Optional.empty(); }
    Optional<Codegen> close(String intermediate, TypeUse target, ResolveCtx ctx);
    Codegen wrap(TypeUse target, ResolveCtx ctx);
    default Optional<Codegen> copy(TypeUse target, ResolveCtx ctx) { return Optional.empty(); }
    …
}

public interface Presence extends Container {
    Codegen wrap();
    Codegen ofNullable();
    default Optional<Codegen> valueOrNull() { … }
    default Optional<Codegen> asOptional() { … }
    default Optional<Codegen> withDefault(Codegen value) { … }
    default Codegen adopt(Presence other) { … }
    default Codegen map() { … }
    default Codegen flatMap() { … }
    …
}

public interface TextForm extends Extension {
    default Optional<Codegen> toText(TypeMirror type, ResolveCtx ctx) { … }
    default Optional<Codegen> fromText(TypeMirror type, ResolveCtx ctx) { … }
    …
}
```

- A strategy gives such code to a rule without a lambda around it: `Rule.of(WRAP, "wrap", STEP, sequence.wrap(target, ctx), from(element))`.
- `close.after(mapped)` puts the value of one code into a different one, and keeps the form of `close`. It replaces the chains of `UnaryOperator<CodeBlock>`. `with` does the same inside of a code.
- `with` changes only `value()`. The values with a name and the bodies stay. `NullnessCrossing` needs this, because its rule has two values.

```mermaid
flowchart LR
    O["open()"] --> M["map(lambda)"] --> C["close(…)"]
    subgraph rule[one rule of SequenceMapping]
    O
    M
    C
    end
    C -->|"form of close"| E[engine]
```

*Alternative:* an own type for code around one value. Rejected: a second type to learn, and it could not ask for a free name. `CollectList` shows that such code needs one.

*Alternative:* a second method such as `canClose` for each optional operation. Rejected: two answers that can disagree.

### D3: The code states its form

| Form | Meaning | Users |
|---|---|---|
| `EXPRESSION` | an expression that has the target type of the rule at each place | nearly all |
| `INFERRED` | an expression whose type the compiler finds only from its place, such as `new ArrayList<>(…)` | `wrap` and `copy` of `List` and `Set`, and the copy of a `Collection` or a `Map` |
| `STATEMENTS` | a complete method body that returns the value | `EnumConversion`, `SubtypeDispatch` |

The engine adds a cast to an `INFERRED` expression where Java gives it no target type: the result of a lambda, a local variable with `var`, and the argument of a helper method. These are the places where it adds a cast today.

The following logic of the engine then has no more need for a name of a type:

- `ExpressionTypes.WRAPPED`, `CREATING`, `isWrapped`, `isWrappable` and `isNewCollection` are removed. A collection in a wrapper of `Collections` names its type arguments, so its container states `EXPRESSION`, and there is no cast. Today the engine repeats this decision.
- A step of the kind `COPY` no longer gives the type of its source as its own type. Its form says all that is necessary.

Other facts stay in the engine, because they come from the plan: the declared return type of a called method, a value that is passed on, and the content of a `WRAP` step, which needs its declared type inside of a generic container.

*Alternative:* the code states the type of its expression, as the proposal first said. Rejected: the author would have to make the type `BoxImpl<String>` only so that the engine can see that it is not `Box<String>`.

*Alternative:* a cast around each expression without a target type. Rejected: a cast that is not necessary is a warning with `-Xlint:cast`, and an error in a project with `-Werror`.

### D4: A rule and its premises

- `Rule.of(kind, label, weight, code, premises)` is the only factory. `Kind.BRANCH` and `Kind.EACH` are stated by the strategy, as each other kind.
- The names of the premises of one rule must be different. `Rule.of` throws an `IllegalArgumentException` with the label and the name. The extension guard reports it with the class of the extension.
- `Premise.branch(name, subtype, target)` gets a name, because a rule has more than one. `SubtypeDispatch` numbers them.
- `value(name)` and `body(name)` throw an `IllegalStateException` if the rule has no such premise. The text has the label of the rule, the name, and the names that exist. `value()` and `body()` do the same if there is not exactly one. The guard already covers the rendering.

So "a premise and its code fit together" is checked when the code renders, and not when the rule is made. A check at `Rule.of` is not possible: the code is a function. A compile test for an extension finds the error, as today, but now with a text that says what is wrong.

### D5: How the engine renders a step

```mermaid
flowchart TD
    S[step] --> F{form}
    F -->|EXPRESSION, INFERRED| X[render the code in place]
    F -->|STATEMENTS| R{complete body possible?}
    R -->|yes: method or lambda| B[local variables, then the statements]
    R -->|no| H{has the rule bodies?}
    H -->|no| P["shared helper method, parameters only"]
    H -->|yes| I["helper method of the instance, with each value that a body reads"]
```

- `StepCode` implements `CodeContext`, and `StepBody` implements `Body`. They replace `IncomingValuesImpl`, the three render contexts, `EntryExpression` and most of `BranchStatements`.
- The two helper methods stay different. The first one is equal for two mapper methods and is shared, and `percolate.helpers.static` applies to it. The second one can call methods of the mapper.
- A helper method without bodies gets names of its own. Today the code of a helper takes its names from the mapper method, so a name can be equal to the parameter `source` of the helper. No built-in code asks for a name there, so this was found by reading and not by a test.
- The source of a rule with the kind `BRANCH` gets a local variable, because the code reads it for each test. Today the engine sees this from the class `BranchCodegen`.
- Statements at the start of a method now get the local variables of their values, as each other body does.

### D6: The remaining uses in the engine

`SourceReads` and `TypeShapes` ask `valueOrNull().isPresent()`. `Accesses` uses the code of `valueOrNull()` as the code of a `Read`. Its question "is this a `ScopeCodegen`?" becomes "has the rule one body?", which its check of the premises already contains.

`MemberRequest` does not change. Its body is a `CodeBlock`, because equal bodies give one member.

### D7: Choices that were made during the implementation

The names of D6 are the names of the code. These choices add detail to D1 to D5:

- Each rendering of a body declares its own local variables, thus `lambda()` and `value()` of one body do not see the variables of each other.
- A body whose variable the code reads itself, and a body without a variable, has no `lambda()` and no `variable()`. Each of the two throws an `IllegalStateException` that names the step and the premise. `isIdentity()` is `false` for such a body.
- A rule that renders statements and has bodies gets local variables for its operands, as each other body. The parameters of its helper method are the operands and the values that a body reads from outside.
- A cast of an inferred expression is added only if the declared type is a reference type.
- A lambda does not take the "given back" path for a step of the kind `COPY`.
- The engine reads the premises of a step in two lists, those with a value and those with a body.
- The implementation of `Codegen.inferred`, `statements` and `after` is package-private, so the public types stay three.
- `CollectList` takes the name of the collected list from `newName("collected")`, so a second one in one method gets a different name.
- Whether a body gives its variable back is only the answer of `isIdentity()`. The comparison of types that some strategies did themselves is removed.
- `HelperCalls` in the processor renders the calls of the two helper methods, so that `MethodBody` stays small.
- The manual shows the contract with two new compiled examples, `CrateContainer` and `TaggedMapping`. `TaggedMapping` compares the qualified name. If `ResolveCtx` looks up a type by name and finds only a source file of this name on the classpath, javac compiles the file implicitly and warns, which is an error with `-Werror`. This is how javac works, and this change does not cause it. The tests of the manual have the sources of the examples on the classpath.

Choices that were made during the verification:

- The errors of the engine about a premise or a member carry the extension that gave the step, as the cause of the exception (`StepOrigin`). The stack trace is not sufficient: a code such as `CodeContext::value`, or a default of `Presence`, has no frame of the extension. The step that the engine makes for a read of a path has no origin, so there the stack trace decides.
- The first question for a body states how its variable is read. A later `body(premise, variable)` with a different expression is an error, and so is one for a body without a variable. A later `body(premise)` gives the same body.
- The form is that of the code of the rule, and the engine decides about the place. `PresentValue` selects one of two codes only when it renders, so the rule states the form of the code that it expects: the one that passes the value on, if `DirectAssign` passes such a value on, and else the other one. For this code it adds no cast itself. "Inferred if one of the two is" is not possible, because the cast on the other code, such as `new CrateImpl<>(x).map(…)`, is redundant. A value is not passed on if the mapping names a method with `using`, because the body then calls the method.
- `CollectList` puts the close of a sequence inside of its own lambda, so it adds that cast itself. `BlockingFlux` renders its other code inside of its own only for `java.util.List`, whose close states no form.
- A diamond that creates the declared class from its value is not `inferred`: its type does not come only from the place, and javac reports a cast to it as redundant.
- A presence type that adopts another one puts the read of the value inside of its own code, such as `justOrEmpty(…)`, where the engine adds no cast. If the read is `inferred`, `Adoption`, a collaborator of `PresentValue`, gives `adopt` a view of the other presence type (`CastPresence`). Its `valueOrNull()` has a cast to the content type, and its `asOptional()` one to an `Optional` of it. The SPI does not change.
- A body can be rendered two times, as a lambda and apart. The second rendering starts with the names of the first one, so a helper method that both need is the same one. A lambda of statements that were rendered apart calls their helper method, so no helper method stays without a call.
- A step that maps a value to a copy of itself and gives it back stays a fact of the plan (`ExpressionTypes.infers`), as the facts in D3.

## Risks / Trade-offs

- [An `inferred` read gives a generic type, such as a `List<String>`, and a different container adopts it] → The cast is unchecked, as each cast that percolate adds to an `inferred` expression of a generic type.
- [A code asks a body with statements for `lambda()` and then for `value()`, and uses only the lambda] → The helper method of `value()` has no call. No code of percolate does this.
- [An author forgets `Codegen.inferred` for a container with a diamond] → The generated code does not compile in a nested mapping, as today. The manual shows the case, and the Javadoc of `wrap` and `copy` names it.
- [An author reads one value two times, and the source is evaluated two times] → As today. The Javadoc of `value` says it.
- [The port is one large commit] → The old and the new `Codegen` have one name and cannot exist beside each other. The spike shows that the port is mechanical. The test files are ported in the same commit.
- [Names in generated code change] → The names follow the order in which the code asks. The port keeps the order, and a comparison of the generated examples proves it (task 2.6).
- [`Body` and `CodeContext` are general names] → They stand beside `ResolveCtx` and are used only in code for generated code. `organize-spi-packages` can give them a package of their own.

## Migration Plan

1. Add failing tests for the errors of the proposal.
2. Port the SPI, the engine and all extensions in one step.
3. Add the new checks and the new texts of errors.
4. Write the manual and the migration page.
