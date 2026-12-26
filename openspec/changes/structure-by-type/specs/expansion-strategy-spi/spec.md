# Spec Delta

## ADDED Requirements

### Requirement: A rule states its kind

A rule SHALL state what it does with the value: use, copy, call, map a present value, map each element, wrap, convert or build. The engine SHALL order the kinds. A strategy SHALL NOT be able to change this order with a weight.

#### Scenario: A cheap rule of a later case
- **WHEN** a strategy offers to wrap a sequence with the weight 0, and the sequence can be mapped by element
- **THEN** the elements are mapped

### Requirement: A weight counts the steps of a conversion

A weight SHALL compare only conversions of plain values and accessors. `Weights.STEP` SHALL be one step. A strategy MAY add `Weights.TIE_BREAK` to the worse one of two equal conversions.

#### Scenario: Two direct conversions
- **WHEN** two strategies convert `Instant` to `String` in one step, and one of them adds the tie-break
- **THEN** the other one is selected without an ambiguity

## REMOVED Requirements

### Requirement: Source-facing SourceProjection SPI
**Reason**: A sequence states how it is opened.
**Migration**: Declare a sequence or a presence type.

### Requirement: A weight leaves room between two steps
**Reason**: Containers and methods have no weight.
**Migration**: See "A weight counts the steps of a conversion".

### Requirement: Weights.METHOD constant
**Reason**: The structure decides if a method is called.
**Migration**: State the kind "call".

### Requirement: Weights.CONTAINER constant
**Reason**: The structure decides if a container is mapped.
**Migration**: State the kind of the rule.

## MODIFIED Requirements

### Requirement: SPI package isolation

The percolate-spi Gradle module SHALL ship a package `io.github.joke.percolate.spi` containing exactly the strategy-author surface: the author interfaces `ExpansionStrategy`, `Sequence` and `Presence` (both a `Container`) plus the `Conversion` / `Accessor` archetype bases; the immutable question and answer types (`Goal`, `Premise`, `Rule`, `Refusal`, `Read`, `Answer`, `Place`, `Nullability`); the `ResolveCtx` interface; the codegen interfaces (`Codegen`, `OperationCodegen`, `ScopeCodegen`, `BodyCodegen`, `IncomingValues`); the `Receiver` / `ThisReceiver` / `CallableMethods` / `MethodCandidate` / `ResolvedMethod` types; the `LiteralCoercion` helper; and the `Weights` utility. The module SHALL depend only on JDK types plus the relocated `percolate-javapoet` module — the codegen interface surface's `CodeBlock` is `io.github.joke.percolate.javapoet.CodeBlock` (see `javapoet-relocation`). It SHALL NOT depend on `com.palantir.javapoet`, `percolate-annotations`, or `percolate-processor`.

The package SHALL NOT contain `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, `ScopeTransition`, `SourceStep`, or `ElementSeed` — these are removed or replaced by the `Goal` / `Rule` / `Premise` / `OperationCodegen` surface.

The package SHALL declare `@NullMarked` via `package-info.java`.

Built-in strategies SHALL ship from a separate Gradle module `percolate-strategies-builtin` whose only compile dependency is `percolate-spi`. They SHALL NOT import any class from `io.github.joke.percolate.processor.graph` or `io.github.joke.percolate.processor.stages.expand`. This invariant SHALL be enforced structurally by the module compile graph: `percolate-strategies-builtin`'s `build.gradle` declares no compile dependency on `percolate-processor`.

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
- **THEN** none reference any class in `io.github.joke.percolate.processor.graph.*` or `io.github.joke.percolate.processor.stages.expand.*`

#### Scenario: SPI module has no dependency on annotations or processor
- **WHEN** `spi/build.gradle` is inspected
- **THEN** it declares neither `project(':annotations')` nor `project(':processor')` on any `compile` / `implementation` / `api` configuration
- **AND** its only non-JDK `api` dependency is `project(':percolate-javapoet')`, and it declares no dependency on `com.palantir.javapoet:javapoet`

### Requirement: Strategy author mixins

The `percolate-spi` module SHALL provide the convenience bases `Conversion` (a unary `target ← input` conversion) and `Accessor` (a source-path-segment accessor), both on the `ExpansionStrategy` surface. A container SHALL NOT be a strategy: it implements `Sequence` or `Presence`. There SHALL be no candidate-iterating mixin, because the engine, not the strategy, sources inputs. The `Conversion` base wires each author-declared input into a rule with one `from` premise; the `Accessor` base reads the segment and parent type and wires the `Read`.

#### Scenario: No candidate-iterating mixin exists
- **WHEN** the `io.github.joke.percolate.spi` package is inspected
- **THEN** there is no `CombinatorialMatch` (or any mixin whose default `expand` iterates `demand.candidates()`)

#### Scenario: A container is authored on the uniform surface
- **WHEN** a developer declares a container
- **THEN** it implements `Sequence` or `Presence` with its type predicate and its snippets, and it gives no rule

#### Scenario: A conversion or accessor is authored on its archetype base
- **WHEN** a developer declares a unary conversion or a source accessor
- **THEN** it extends `Conversion` (supplying the input-typed conversion steps) or `Accessor` (supplying the member match for the segment), and the base wires the rule or the read — the author reads no candidates

### Requirement: Built-in service registration smoke spec

The `percolate-strategies-builtin` module SHALL contain a Spock specification at `strategies-builtin/src/test/groovy/io/github/joke/percolate/spi/builtins/BuiltinServiceRegistrationSpec.groovy` that asserts the cross-module contract: when `percolate-strategies-builtin` is on the classpath, `ServiceLoader.load(ExpansionStrategy.class)` discovers exactly the expected built-in classes. There is a **single** strategy SPI interface (`ExpansionStrategy`); there is no separate `Bridge` / `GroupTarget` / `PathSegmentResolver` registration.

The spec SHALL assert that `ServiceLoader.load(ExpansionStrategy.class)` discovers, at minimum, the shipped built-ins: `DirectAssign`, `MethodCallBridge`, `ConstructorCall`, `FluentBuilder`, `ProtobufBuilder`, `WithBuilder`, `SideLocatedBuilder`, `WidenPrimitive`, `PrimitiveWrapperConversion`, `ConstantValue`, `NullnessCrossing`, `PresentValue`, `SequenceMapping`, `ValueWrapping`, `ContainerCopy`, `GetterPathResolver`, `FieldPathResolver`, and `MethodPathResolver`.

The spec SHALL assert that `ServiceLoader.load(Container.class)` discovers `ListContainer`, `SetContainer`, `ArrayContainer`, `StreamContainer` and `OptionalContainer`.

The spec SHALL additionally assert that superseded classes (the per-operation container bridges such as `OptionalUnwrap`, `SetCollect`, `ListCollect`, `ListWrap`, `IterableUnwrap`; the former `GetterRead` and `RecordPathResolver`; and the separate `DefaultValue` strategy folded into `NullnessCrossing`) are NOT discovered.

The spec SHALL be tagged `@spock.lang.Tag('unit')` and SHALL NOT invoke `ExpansionHarness` or any expansion-pipeline code. Its sole concern is verifying that the `META-INF/services/...` files generated by `auto-service` correctly register the strategy classes under `ExpansionStrategy`.

#### Scenario: ServiceLoader discovers all expected ExpansionStrategy builtins
- **WHEN** `ServiceLoader.load(ExpansionStrategy.class)` is invoked from `BuiltinServiceRegistrationSpec`
- **THEN** the returned classes contain, as a subset, `DirectAssign`, `MethodCallBridge`, `ConstructorCall`, `FluentBuilder`, `ProtobufBuilder`, `WithBuilder`, `SideLocatedBuilder`, `WidenPrimitive`, `PrimitiveWrapperConversion`, `ConstantValue`, `NullnessCrossing`, `PresentValue`, `SequenceMapping`, `ValueWrapping`, `ContainerCopy`, `GetterPathResolver`, `FieldPathResolver`, and `MethodPathResolver`

#### Scenario: Superseded builtins are absent
- **WHEN** the discovered `ExpansionStrategy` set is inspected
- **THEN** it contains no class named `IterableUnwrap`, `OptionalUnwrap`, `SetCollect`, `ListCollect`, `ListWrap`, `GetterRead`, `RecordPathResolver`, or `DefaultValue`

#### Scenario: Spec does not depend on the expansion pipeline
- **WHEN** the source of `BuiltinServiceRegistrationSpec` is inspected
- **THEN** no import references `io.github.joke.percolate.processor.*`
- **AND** no invocation of `ExpansionHarness`, `ExpandStage`, or `ProcessorModule` appears

### Requirement: Each built-in strategy binds to ExpansionStrategy

Every built-in strategy (`ConstructorCall`, `DirectAssign`, `MethodCallBridge`, the four builder strategies `FluentBuilder` / `ProtobufBuilder` / `WithBuilder` / `SideLocatedBuilder`, the strategies for sequences and presence, and the `Getter` / `Method` / `Field` path resolvers) SHALL implement `ExpansionStrategy` (directly or via a base — `Conversion` / `Accessor`) and SHALL register via `@AutoService(ExpansionStrategy.class)`. Their generated code (the codegen each emits) is unchanged; only the SPI binding and result type change.

`DirectAssign` SHALL be target-driven: for any goal whose source and target are no container that percolate copies (see `container-expansion`), it emits a single identity `Rule` (label `assign`, weight `Weights.NOOP`) whose lone premise is a `source` premise, nullness-transparent to the goal — the engine uses the source as it is if it fits, and else the rule does not apply.

#### Scenario: built-ins register under the unified service type
- **WHEN** the source of any built-in strategy in `strategies-builtin/` is inspected
- **THEN** it carries `@AutoService(ExpansionStrategy.class)`
- **AND** it implements `ExpansionStrategy` directly or through a base

#### Scenario: The builder strategies bind like every other built-in
- **WHEN** the sources of `FluentBuilder`, `ProtobufBuilder`, `WithBuilder`, and `SideLocatedBuilder` are inspected
- **THEN** each implements `ExpansionStrategy` directly and carries `@AutoService(ExpansionStrategy.class)`

#### Scenario: DirectAssign emits a zero-cost identity for the goal
- **WHEN** `DirectAssign` is asked for a goal with a type that percolate does not copy
- **THEN** it emits one `Rule` of weight `Weights.NOOP` with a single `source` premise carrying the type and nullness of the target
- **AND** the rule applies only if the source of the goal fits that premise

#### Scenario: DirectAssign makes no offer for a copied container
- **WHEN** `DirectAssign` is asked for a goal with a `List`, `Set`, `Collection`, `Map` or an array
- **THEN** it emits no rule, and the strategy for the copy emits one with a non-null premise
