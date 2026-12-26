# Design

**Warning: this change shifts the architecture.** Construction and names leave the search. The search then only answers how a type becomes a different type.

## Context

- After `conversion-goals`, a tree of bindings exists for each method, but nothing checks it before the search.
- `REVIEW-2.0.0/notes/a3-construction.md` contains the matrix of target classes and the texts of today. This part of the design was not prototyped.
- A type of the same compilation can be incomplete in the first round, because Lombok adds its members later. The step for a mapper is then repeated in the next round.

## Goals / Non-Goals

**Goals:**
- A wrong name never reaches the search.
- One place knows the properties of a target type.

**Non-Goals:**
- `@MapAll`, an update of an existing object, and a selection of the constructor for one mapping.
- Substitution of type arguments and accessibility: `accessible-members`. This change calls one method for "the members of a type", so that change has one place to correct.

## Decisions

### D1. Two layers

```mermaid
flowchart LR
    D[declarations of a method] --> T[binding tree]
    P[properties of the source types] --> T
    H[shape of the target type] --> T
    T -->|errors: name, contradiction, incomplete| E[diagnostics]
    T -->|no error| G[goals: one for each binding]
    G -->|errors: no conversion, ambiguity, null| E
```

The tree has one node for each declared or required target property. A node has exactly one supply: a source path, a constant, children, or "unset".

### D2. The shape of a target type

A strategy answers a new question: "how is this type built". The answer has the properties (name, type, required or optional) and the code that builds it. The first answer in this order is taken for each target of this type:

1. a builder, with the conventions in their present order
2. the canonical constructor of a record
3. the only accessible constructor with parameters, and setters for the other properties
4. a constructor without parameters, and setters

A class with more than one accessible constructor uses 4 if it has a constructor without parameters. If not, it is an error, and the text proposes a method of the author.

The alternative is to let each rule report the properties that it leaves out. Rejected: the declarations would still select the form.

### D3. Completeness

Each property of the shape needs a supply. `@Unset` is permitted only for an optional property, and it is an error for a name that does not exist or that has a supply. It takes a list of names and is written on the method.

A type that a conversion method creates has no shape in this mapping, so nothing is checked there.

### D4. A path into a sequence

A target path or a source path that continues after a sequence is an error. The text proposes a method for the element. A path continues after an `Optional` and after a `@Nullable` step in the same way: the rest of the path is then absent, too.

### D5. Positions and rounds

A mapper that is deferred keeps only its name. When processing ends, the pipeline runs for it one more time, so each error gets the position of the declaration from live elements. An error for a name in an incomplete type can disappear in the next round, so it stays transient.

The first plan kept the signature of the method and the index of the annotation. It was rejected during the implementation: to find an annotation again, a class of the processor must read raw annotations, which the architecture rule `engine-reads-no-raw-annotation` forbids. A second run for a mapper that fails costs time only in a compilation that fails.

If percolate reports the reason, the generic second error of the base processor ("was unable to process this interface") must not appear. `BasicAnnotationProcessor` reports it for each element that a step gives back. The step thus gives back nothing, and keeps and repeats its deferred mappers itself, with `SuperficialValidation` for completeness. No subclass or reflection is needed.

### D6. All errors at one time

An error in one method does not stop the check of a different method. A method with an error in its tree is not searched.

## Risks / Trade-offs

- [Mappers with many optional properties need long `@Unset` lists] → This is the intended information. `@MapAll` can reduce the other lines later.
- [A Lombok builder is preferred to the constructor now, so defaults of the builder can appear in a result] → The migration page names this. Each property needs a supply, so only a property with `@Unset` can get such a default.
- [An own form of construction needs the new question] → The page for authors shows a static factory as an example.

## Corrections during the implementation

The plan was written before `conversion-goals` and `structure-by-type`. These points are different in the code of today:

- The search uses goals (`GoalKey`, `GoalSearch`) and the cases of `Structure`. The case "declared parts" is `DeclaredCase`.
- The tree is `Binding`, built by `BindingTree`. The new stage `ResolveNamesStage` runs before the expansion. It resolves all names, checks each tree against the shape, and gives the trees to `ExpandStage`.
- `@MapEnum` is checked by the strategy (unknown constants, a second override) and by the check for unused options (a method without an enum). The processor knows no enum.

## Decisions during the implementation

- D2: the SPI gets `ExpansionStrategy.shapes` and `properties`, `Shape` with a fixed order for each form, and `Property`. `Goal.members()` is removed: no strategy needs the declarations.
- D4: `SourceReads` reads through a presence that can be read without blocking, so no strategy knows paths through an `Optional`.
- For two sequences, the refusal of the self-call is left out, because the reason of the structure rule would be a second error for the same cause.
- Each error of a method starts with its signature. A refusal that has no conversion names the missing conversion for the element, not the self-call of the method.
- A source that is not an enum gets no answer from the enum strategy (before: a refusal), because the refusal hid the true reason.
- A misspelled target name stands for the property that it looks like, so one wrong name gives one error.
- A nearly equal name is matched without the case of its first letter.
- A generated signature in a text shows type annotations as the compiler prints them.
- `Shape` has `rule(names)` and no getter for the function, so a refused form has no function that only throws.
- The list of properties in an error leaves out `clone`, `hashCode` and `toString`, also if a class declares them again, as each Lombok `@Value` class does. A path can still read them.
- The words "port", "scope", "graph", "producer", "plan" and "tgt" were searched in all string literals of the main sources. They occur only in the files of the debug graphs, which the option for debugging writes, and in the warning that such a file cannot be written.

## Decisions of the verification

- A method of a builder can be no property (`Property.extra`, `ExtraMethods`), decided by the author on 2026-12-26: `tag(String)` of a Lombok `@Singular` field is not demanded. The rule of the author is "the name corresponds to nothing on the class". It alone would silently drop a property whose method has a different name than its field (`zip` for `zipCode`, or the parameters of a `@Builder` constructor that computes one field). So it applies only if the other methods cover the data of the class: each instance field that is not transient, and each abstract accessor. The cost: a class with a field that the builder does not set, such as an initialized `final` field, still demands each method; the author names them in `@Unset`. The rule is safe in one direction only: it never hides a field.
- A method of a builder that returns a type variable bounded by its declaring class returns the builder (`B extends Base<B>`). Without this, each inherited method of a generic base builder or of a `@SuperBuilder` parent was silently no property. The `builder()` of the target wins over the inherited one. Both are a small part of the members query of `accessible-members`. Methods with `$` in their name are helpers of Lombok.
- An error of one method (an option without an effect) marks only this method. Before, it hid the missing conversions and the `@MapEnum` errors of the mapper.
- The names are also checked for a method with a rejected declaration; only the missing supplies are left out, because the tree does not have each declaration.
- A type with a supertype that does not exist yet has no inherited members and no error of its own. `CompileResolveCtx.membersOf` reports such a type with a transient error, so the mapper is deferred. Without this, a mapper was generated that silently left the inherited properties out. It happened for a Lombok `@SuperBuilder` with a parent in 13 of 30 compilations of the same sources, and for a superclass of a different processor.
- A binding into an element of a sequence is reported one time: its source is not checked, because both belong to a method for one element.

## Changed integration tests

| Spec | Change | Class |
|---|---|---|
| `ConstructionMatrixSpec`, `DeclarationMatrixSpec` | the column `today` is removed, the targets are reached | announced |
| `AuthorDiagnosticsSpec` | new: one compile test for each text | new |
| `SameModuleLombokSpec` | new: a mapper of a Lombok class of the same compilation, in both orders of the processors | new |
| `ReactorSelfCallSpec`, `NullableElementSpec`, `SelfCallSpec`, `ReturnValueSourceSpec` | the message names the missing conversion, also for elements | announced |
| `NullContradictionSpec`, `ElementContradictionSpec`, `SelectionByCostSpec` | the signature before the message is removed in the comparison | same meaning |
| `DeclaredSourceSpec`, `DeclaredDefaultSpec`, `FormatAgainstMethodSpec`, `AmbientDiagnosticsNegativeSpec` | new texts | same meaning |
| `EnumConversionCoverageSpec` | a source that is not an enum gives "no conversion" | announced |
| `RejectedRouteOptionSpec` | two constructors are an error now, so the spec uses a mapper method against a built-in conversion with `format` | announced |
| `SetterOptionDocExampleSpec`, `ConstructionPreferenceDocExampleSpec` | the features of the removed option are deleted | announced |
| docs examples `BuilderMapper`, `SetterMapper` | `@Unset` for the properties that keep the default | announced |
