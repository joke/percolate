# Spec Delta

## MODIFIED Requirements

### Requirement: Per-strategy unit spec presence, naming and location

Every concrete class that is registered as an extension, is a `Conversion`, `Construction`, `Accessor`, `RuleStrategy` or `Container`, and is shipped from the `percolate-strategies-builtin` module SHALL have a corresponding Spock specification named `<StrategyClassSimpleName>Spec.groovy`.

The spec SHALL reside at `strategies-builtin/src/test/groovy/io/github/joke/percolate/builtins/<StrategyClassSimpleName>Spec.groovy` (mirroring the strategy's main-source package). The spec SHALL `extend spock.lang.Specification` and SHALL carry the annotation `@spock.lang.Tag('unit')` at the class level.

The shipped built-in strategies and their required specs are: `DirectAssignSpec`, `MethodCallBridgeSpec`, `ConstructorCallSpec`, `FluentBuilderSpec`, `ProtobufBuilderSpec`, `WithBuilderSpec`, `SideLocatedBuilderSpec`, `WidenPrimitiveSpec`, `PrimitiveWrapperConversionSpec`, `ConstantValueSpec`, `NullnessCrossingSpec`, `PresentValueSpec`, `SequenceMappingSpec`, `ValueWrappingSpec`, `ContainerCopySpec`, `OptionalContainerSpec`, `ListContainerSpec`, `SetContainerSpec`, `ArrayContainerSpec`, `StreamContainerSpec`, `GetterPathResolverSpec`, `FieldPathResolverSpec`, and `MethodPathResolverSpec`.

The superseded per-operation container specs (`IterableUnwrapSpec`, `OptionalUnwrapSpec`, `OptionalWrapSpec`, `ListWrapSpec`, `SetWrapSpec`, `OptionalCollectSpec`, `SetCollectSpec`, `ListCollectSpec`, `ArrayCollectSpec`, `SetMapSpec`, `ListMapSpec`, `OptionalMapSpec`), and `GetterReadSpec` / `SingletonSpec` / `RecordPathResolverSpec`, SHALL NOT exist — the corresponding strategies were folded into the one-class-per-container-type strategies or otherwise removed.

#### Scenario: Every builtin has a matching spec
- **WHEN** the contents of `strategies-builtin/src/main/java/io/github/joke/percolate/builtins/` and `strategies-builtin/src/test/groovy/io/github/joke/percolate/builtins/` are inspected
- **THEN** for every concrete class in the main tree registered for `Extension` that has one of these roles, a sibling `<SimpleName>Spec.groovy` file exists in the test tree

#### Scenario: The built-in strategy specs are present
- **WHEN** the test tree is inspected
- **THEN** `DirectAssignSpec`, `MethodCallBridgeSpec`, `ConstructorCallSpec`, `FluentBuilderSpec`, `ProtobufBuilderSpec`, `WithBuilderSpec`, `SideLocatedBuilderSpec`, `WidenPrimitiveSpec`, `PrimitiveWrapperConversionSpec`, `ConstantValueSpec`, `NullnessCrossingSpec`, `PresentValueSpec`, `SequenceMappingSpec`, `ValueWrappingSpec`, `ContainerCopySpec`, `OptionalContainerSpec`, `ListContainerSpec`, `SetContainerSpec`, `ArrayContainerSpec`, `StreamContainerSpec`, `GetterPathResolverSpec`, `FieldPathResolverSpec`, and `MethodPathResolverSpec` are all present
- **AND** each extends `spock.lang.Specification` and carries `@spock.lang.Tag('unit')`

#### Scenario: Removed strategies have no specs
- **WHEN** the test tree is inspected
- **THEN** no file named `IterableUnwrapSpec.groovy`, `OptionalUnwrapSpec.groovy`, `OptionalWrapSpec.groovy`, `ListWrapSpec.groovy`, `SetWrapSpec.groovy`, `OptionalCollectSpec.groovy`, `SetCollectSpec.groovy`, `ListCollectSpec.groovy`, `ArrayCollectSpec.groovy`, `SetMapSpec.groovy`, `ListMapSpec.groovy`, `OptionalMapSpec.groovy`, `GetterReadSpec.groovy`, or `RecordPathResolverSpec.groovy` exists

#### Scenario: Specs are tagged as unit
- **WHEN** any one of the required strategy specs is inspected
- **THEN** the class is annotated with `@spock.lang.Tag('unit')` (the Spock-package `Tag`, not `org.junit.jupiter.api.Tag`)
- **AND** the class extends `spock.lang.Specification`

### Requirement: Builtin unit specs are mock-based over the ResolveCtx seam

Every per-strategy **unit** spec directly under `strategies-builtin/src/test/groovy/io/github/joke/percolate/builtins/` (excluding the `e2e/` subpackage) SHALL exercise its strategy against a **Spock-mocked** `io.github.joke.percolate.spi.ResolveCtx`, stubbing the seam questions the strategy asks (`isType`/`isAssignable`/`isAssignableType`/`isSameType`/`typeNamed`/`members`/`everyMember`/`callableMethods`/…) per scenario. No unit spec SHALL construct a `com.sun.source.util.JavacTask`, a `com.google.testing.compile.Compiler`, or any `Types`/`Elements` pair — there SHALL be **no javac** on the unit path. The former javac fixtures `TypeUniverse` and `PrivateTypeUniverse` are both deleted (see the `expansion-test-harness` capability); no unit spec SHALL reintroduce them or any equivalent shared type substrate.

Every `javax.lang.model.type.TypeMirror` and `javax.lang.model.element.Element` a unit spec passes SHALL be an **opaque, never-stubbed token** (a bare `Mock()` or a distinct object identity): the spec SHALL NOT stub a `TypeMirror`/`Element` method to return type-internal behaviour, because the seam — not the mirror — answers every type question. The spec SHALL give the seam the `TypeUse` that holds the token, with the nullness that the strategy uses.

#### Scenario: No javac substrate in any builtin unit spec
- **WHEN** the imports of every per-strategy unit spec under `…/builtins/` (excluding `e2e/`) are inspected
- **THEN** none imports `com.sun.source.util.JavacTask`, `com.google.testing.compile.Compiler`, `com.google.testing.compile.JavaFileObjects`, or any `io.github.joke.percolate.spi.test` javac fixture (the deleted `TypeUniverse`/`PrivateTypeUniverse`)

#### Scenario: The seam is mocked and its questions are stubbed
- **WHEN** a builtin unit spec exercises its strategy
- **THEN** it holds a `ResolveCtx ctx = Mock()` and stubs the seam questions the scenario needs (e.g. `ctx.isType(nonNull(type), 'java.util.List') >> true`)
- **AND** it asserts the returned `Rule` metadata, never invoking `render(...)`

#### Scenario: TypeMirror is an opaque never-stubbed token
- **WHEN** a builtin unit spec passes a `TypeMirror` or `Element` to its strategy
- **THEN** that value is a bare `Mock()` (or a distinct identity) with no stubbed `TypeMirror`/`Element` method
- **AND** the type answers the strategy needs come from the mocked `ResolveCtx`, not from the mirror

### Requirement: The builtin unit suite is mutation-tested under threaded pitest, sharing the uniform threshold

The `strategies-builtin` module SHALL run pitest mutation testing over its `@Tag('unit')` suite as part of `check`, threaded (`threads = availableProcessors()`), using the `pitest-history-plugin` for incremental analysis. `strategies-builtin` SHALL meet the same shared `mutationThreshold`/`coverageThreshold`/`testStrengthThreshold` as every other enrolled module (see `test-coverage-tooling`) — no per-module override or tolerant floor SHALL be configured. pitest SHALL be scoped to the unit suite only and SHALL NOT run against the `e2e/` compile-test suite.

#### Scenario: pitest runs on the strategies-builtin unit suite under check
- **WHEN** `check` runs for `strategies-builtin`
- **THEN** pitest executes against the `@Tag('unit')` specs and enforces the shared mutation/coverage/test-strength thresholds, with no per-module override

#### Scenario: pitest is scoped away from the e2e suite
- **WHEN** the `strategies-builtin` pitest configuration is inspected
- **THEN** it targets the unit suite and excludes the `…/builtins/e2e/` compile tests

### Requirement: Mocking boundary

The `io.github.joke.percolate.spi.ResolveCtx` seam SHALL be Spock-mocked (`ResolveCtx ctx = Mock()`) in every strategy unit spec, and the seam questions the strategy asks SHALL be stubbed per scenario. `javax.lang.model.util.Types` and `javax.lang.model.util.Elements` SHALL NOT appear in any strategy unit spec at all — there is no javac on the unit path, so there is nothing to mock or supply.

`javax.lang.model.type.TypeMirror` and `javax.lang.model.element.Element` values SHALL be opaque pass-through tokens (bare `Mock()` or distinct identities) and SHALL NOT be stubbed to return type-internal behaviour. `io.github.joke.percolate.spi.method.CallableMethods` MAY be Spock-mocked when a spec controls the callable-method index, or stubbed directly on the mocked `ResolveCtx` via `ctx.callableMethods() >> …`.

The strategy under test (`DirectAssign`, `WidenPrimitive`, `OptionalContainer`, etc.) SHALL NOT be mocked, stubbed, partially-mocked, or spied. It SHALL be constructed via its public no-args constructor and exercised through its public interface methods.

#### Scenario: The seam is mocked, platform types are absent
- **WHEN** the imports and mocks of any strategy unit spec are inspected
- **THEN** the `ResolveCtx` seam is a `Mock()` whose questions are stubbed, and no `Mock(Types)`, `Mock(Elements)`, `Stub(Types)`, or `Stub(Elements)` appears — nor any `Types`/`Elements` reference

#### Scenario: Strategy under test is plainly constructed
- **WHEN** any strategy spec invokes the strategy under test
- **THEN** the invocation site reads `new <StrategyClass>().<method>(...)` or holds a reference produced by such a call — no `Spy()`, `Mock()`, or `Stub()` wrapping the strategy itself

### Requirement: Conversion strategy unit spec presence and coverage

The two `type-conversion` built-ins SHALL each have a corresponding Spock specification following the established per-strategy pattern: `PrimitiveWrapperConversionSpec.groovy` and `WidenPrimitiveSpec.groovy`, each residing at `strategies-builtin/src/test/groovy/io/github/joke/percolate/builtins/<SimpleName>Spec.groovy`, extending `spock.lang.Specification`, carrying `@spock.lang.Tag('unit')`, exercising its strategy against a **mocked `ResolveCtx`** seam (stubbing `isPrimitive`/`boxed`/`unboxed`/`kind`/`asTypeElement`/… as the scenario needs) over opaque `TypeMirror` tokens, with no javac substrate.

Assertions SHALL be metadata-only per the *Assertion scope is rule metadata only* requirement — specs SHALL assert on the emitted `Rule`'s premise type(s), premise kind and weight, and on the presence/emptiness of the returned `Stream`. Specs SHALL NOT invoke codegen `render(...)` or pin `CodeBlock` output.

`PrimitiveWrapperConversionSpec` SHALL cover at minimum: a boxing happy path (target `Integer` ⇒ one `Rule`, premise `int`, weight `Weights.STEP`), an unboxing happy path (target `int` ⇒ premise `Integer`), and an empty-return precondition (target neither a wrapper nor a primitive with a wrapper).

`WidenPrimitiveSpec` SHALL cover at minimum: a widening happy path asserting the narrower-source rules emitted for a numeric target (e.g. target `long` ⇒ one `Rule` per `byte`, `short`, `char`, `int`, each with weight `Weights.STEP`), an IEEE precision-losing leg (e.g. a rule consuming `long` to produce `double` exists), a `boolean`-target empty-return, and a narrowing empty-return (no rule consuming `long` to produce `int`).

#### Scenario: conversion strategy specs are present and tagged
- **WHEN** `strategies-builtin/src/test/groovy/io/github/joke/percolate/builtins/` is inspected
- **THEN** `PrimitiveWrapperConversionSpec.groovy` and `WidenPrimitiveSpec.groovy` are both present
- **AND** each extends `spock.lang.Specification` and carries `@spock.lang.Tag('unit')`

#### Scenario: PrimitiveWrapperConversionSpec covers boxing, unboxing, and a precondition
- **WHEN** `PrimitiveWrapperConversionSpec.groovy` is inspected
- **THEN** a feature method asserts that a wrapper target emits one `Rule` with the matching primitive premise type and `Weights.STEP`
- **AND** a feature method asserts the unboxing direction (primitive target ⇒ wrapper premise)
- **AND** a feature method asserts an empty `Stream` for a target that is neither a wrapper nor a primitive with a wrapper

#### Scenario: WidenPrimitiveSpec covers widening, an IEEE leg, and rejections
- **WHEN** `WidenPrimitiveSpec.groovy` is inspected
- **THEN** a feature method asserts the narrower-source `Rule`s emitted for a numeric target with weight pinned
- **AND** a feature method asserts a precision-losing IEEE leg is emitted (e.g. `long → double`)
- **AND** a feature method asserts an empty `Stream` for a `boolean` target
- **AND** a feature method asserts no spec is emitted for a narrowing conversion (e.g. `long → int`)

### Requirement: Built-in strategies are organised into feature packages

Each built-in feature SHALL occupy its own package under `io.github.joke.percolate.builtins`, holding every strategy that implements
it together with the `DirectiveReader` that reads its annotation, so that deleting the package deletes the
feature entirely. Only classes serving more than one feature package SHALL remain at the `io.github.joke.percolate.builtins` root —
shared helpers, and the `@Map` reader, whose members are consumed by several features at once and which
therefore belongs to no single one.

Each feature package's unit specs SHALL mirror the package structure.

#### Scenario: A feature's strategies and reader share a package
- **WHEN** the enum-conversion feature is located
- **THEN** its strategy and its `@MapEnum` reader reside in the same package

#### Scenario: Deleting a package deletes a feature
- **WHEN** a feature package is removed from the build
- **THEN** no class outside it references its strategies or its reader

#### Scenario: Only cross-feature classes remain at the root
- **WHEN** the `io.github.joke.percolate.builtins` root package is inspected
- **THEN** every class in it is used by more than one feature package, or is the cross-feature `@Map` reader

#### Scenario: Specs mirror the package structure
- **WHEN** a feature package's unit specs are located
- **THEN** they reside in the matching test package
