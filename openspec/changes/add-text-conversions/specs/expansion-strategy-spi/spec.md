# Spec Delta

## ADDED Requirements

### Requirement: The seam gives the text forms

`ResolveCtx` SHALL give all forms for texts on the processor path, and the forms for one type. A strategy of a third party SHALL be able to get the literal of a type through it. The processor SHALL load the forms one time through the `ServiceLoader`, in a fixed order.

#### Scenario: A strategy with a literal of its own
- **WHEN** a strategy of a third party reads the text of its own annotation for an `int` target
- **THEN** it gets the literal from the form for `int`, without a class of the built-in strategies

#### Scenario: A type without a form
- **WHEN** a strategy asks for the forms of a type that has none
- **THEN** it gets an empty list

### Requirement: The built-in forms are registered

The service registration spec of `strategies-builtin` SHALL assert that the `ServiceLoader` discovers the built-in forms: for `String`, the primitives and their wrappers, `BigInteger`, `BigDecimal`, enums, `UUID`, `URI` and `Locale`.

#### Scenario: All built-in forms
- **WHEN** the registration spec loads the forms
- **THEN** it finds exactly one form for each of these types

### Requirement: A conversion can state that it throws

A step of the `Conversion` base SHALL be able to state that it can throw for a value of its input type. Its rule SHALL then be partial. A step that does not state it SHALL be total.

#### Scenario: A step that can throw
- **WHEN** a conversion gives a step that states that it can throw, and a different strategy gives a total rule for the same goal
- **THEN** the total rule is selected

### Requirement: A strategy can offer a conversion as the last resort

The SPI SHALL have a weight for a conversion that is used only if no route through methods of the author exists. It SHALL be higher than the weight of each usual chain. The built-in conversions of texts, and of numbers to `BigInteger` and `BigDecimal`, SHALL use it.

#### Scenario: A chain of methods
- **WHEN** a chain of three methods and one unboxing gives the target, and a strategy offers one conversion as the last resort
- **THEN** the chain is selected

## MODIFIED Requirements

### Requirement: SPI package isolation

The percolate-spi Gradle module SHALL ship a package `io.github.joke.percolate.spi` containing exactly the strategy-author surface: the author interfaces `ExpansionStrategy`, `Sequence` and `Presence` (both a `Container`), `TextForm` (the text of one type) plus the `Conversion` / `Accessor` archetype bases; the immutable question and answer types (`Goal`, `Premise`, `Rule`, `Refusal`, `Read`, `Answer`, `Place`, `Nullability`); the `ResolveCtx` interface; the codegen interfaces (`Codegen`, `OperationCodegen`, `ScopeCodegen`, `BodyCodegen`, `IncomingValues`); the `Receiver` / `ThisReceiver` / `CallableMethods` / `MethodCandidate` / `ResolvedMethod` types; and the `Weights` utility. The module SHALL depend only on JDK types plus the relocated `percolate-javapoet` module — the codegen interface surface's `CodeBlock` is `io.github.joke.percolate.javapoet.CodeBlock` (see `javapoet-relocation`). It SHALL NOT depend on `com.palantir.javapoet`, `percolate-annotations`, or `percolate-processor`.

The package SHALL NOT contain `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, `ScopeTransition`, `SourceStep`, or `ElementSeed` — these are removed or replaced by the `Goal` / `Rule` / `Premise` / `OperationCodegen` surface.

The package SHALL declare `@NullMarked` via `package-info.java`.

Built-in strategies SHALL ship from a separate Gradle module `percolate-strategies-builtin` whose only compile dependency is `percolate-spi`. They SHALL NOT import any class from `io.github.joke.percolate.processor.internal.graph` or `io.github.joke.percolate.processor.internal.stages.expand`. This invariant SHALL be enforced structurally by the module compile graph: `percolate-strategies-builtin`'s `build.gradle` declares no compile dependency on `percolate-processor`.

#### Scenario: spi package has @NullMarked
- **WHEN** the source of `spi/src/main/java/io/github/joke/percolate/spi/package-info.java` is inspected
- **THEN** the package declaration carries `@org.jspecify.annotations.NullMarked`

#### Scenario: retired SPI types do not exist
- **WHEN** the `io.github.joke.percolate.spi` package source tree is inspected
- **THEN** no class or enum named `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, or `ScopeTransition` exists

#### Scenario: result and context types are present
- **WHEN** the `io.github.joke.percolate.spi` package is inspected
- **THEN** the types `Goal`, `Rule`, `Premise`, `Refusal`, `Read` and the codegen interfaces `Codegen` / `OperationCodegen` / `ScopeCodegen` are present

#### Scenario: Built-in strategies have no forbidden imports
- **WHEN** the import statements of the built-in strategies are inspected
- **THEN** none reference any class in `io.github.joke.percolate.processor.internal.graph.*` or `io.github.joke.percolate.processor.internal.stages.expand.*`

#### Scenario: SPI module has no dependency on annotations or processor
- **WHEN** `spi/build.gradle` is inspected
- **THEN** it declares neither `project(':annotations')` nor `project(':processor')` on any `compile` / `implementation` / `api` configuration
- **AND** its only non-JDK `api` dependency is `project(':percolate-javapoet')`, and it declares no dependency on `com.palantir.javapoet:javapoet`

### Requirement: TypeMirror is an opaque pass-through token

Engine and strategy code SHALL treat every `javax.lang.model.type.TypeMirror` (and `Element`) it handles as
an **opaque pass-through token**: it MAY hold one, store it in a `Rule`/`Premise`, and hand it back to
the `ResolveCtx` seam or to codegen emission, but SHALL NOT invoke a `TypeMirror`/`Element` method on it
(`getKind`, `getTypeArguments`, a cast to `DeclaredType`, …) and SHALL NOT call `Types`/`Elements` directly.
Consequently a unit test's mocked `ResolveCtx` never stubs a method **on** a `TypeMirror`; the mirror is a
never-stubbed opaque token, exactly as `ValidateNoDuplicateTargetsStageSpec` treats the `javax.lang.model`
values it passes through.

This is the default, not an absolute: design (`type-query-seam`) documents a small number of deliberate,
narrow exceptions that read `.getKind()`/cast a `TypeMirror` or `Element` directly with zero
`Types`/`Elements` involvement — the
debug-only `Labels`/`DotRenderer` (cosmetic label formatting, never the basis of a behavioural decision),
and `ValidateSourceParametersStage`, an engine `Stage` that structurally cannot reach a `ResolveCtx` (it is
constructed per-mapper inside `ExpandStage.run` and unavailable to arbitrary stages). These carry no
real-compiler burden and are unit-tested the same mock-free way `ValidateNoDuplicateTargetsStageSpec` already
does.

A `DirectiveReader` is **not** an exception to this rule but a different role entirely: reading
`javax.lang.model` annotation structure is its whole purpose, it lives outside the engine, and
`module-boundaries` confines that reading to it.

#### Scenario: Engine and strategy code ask the seam, not the mirror
- **WHEN** a strategy or engine stage needs a type fact about a `TypeMirror` it holds
- **THEN** it calls a `ResolveCtx` seam method, and never calls a method on the `TypeMirror` or casts it to a `javax.lang.model` subtype
- **UNLESS** it is one of the documented single-hop exceptions (`Labels`/`DotRenderer`, `ValidateSourceParametersStage`)

#### Scenario: A mocked ResolveCtx passes mirrors as never-stubbed tokens
- **WHEN** a unit test drives a strategy or stage with a mocked `ResolveCtx`
- **THEN** the `TypeMirror` values handed in are plain tokens with no stubbed interactions, and the test stubs only seam methods
