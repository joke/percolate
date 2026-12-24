# Expansion Strategy SPI Spec

## Purpose

This spec defines the strategy author surface for the expansion engine: immutable result types, strategy interfaces, built-in strategies, and service registration via ServiceLoader and AutoService.

## Requirements

### Requirement: SPI package isolation

The percolate-spi Gradle module SHALL ship a package `io.github.joke.percolate.spi` containing exactly the strategy-author surface: two author interfaces (`ExpansionStrategy` and the source-facing `SourceProjection`) plus the `Container` base and the `Conversion` / `Accessor` archetype bases; the immutable result/context types (`OperationSpec`, `Port`, `PortType`, `Demand`, `Directive`, `ChildScopeSpec`, `Nullability`); the `ResolveCtx` interface; the codegen interfaces (`Codegen`, `OperationCodegen`, `ScopeCodegen`, `IncomingValues`); the `Receiver` / `ThisReceiver` / `CallableMethods` / `MethodCandidate` / `ResolvedMethod` types; the `LiteralCoercion` helper; and the `TypeProbe`, `Containers`, and `Weights` utilities. The module SHALL depend only on JDK types plus the relocated `percolate-javapoet` module — the codegen interface surface's `CodeBlock` is `io.github.joke.percolate.javapoet.CodeBlock` (see `javapoet-relocation`). It SHALL NOT depend on `com.palantir.javapoet`, `percolate-annotations`, or `percolate-processor`.

The package SHALL NOT contain `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, `ScopeTransition`, `SourceStep`, `Step`, or `ElementSeed` — these are removed or replaced by the unified `OperationSpec` / `Port` / `Demand` / `OperationCodegen` surface.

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
- **THEN** the result type `OperationSpec`, the port type `Port`, the demand context `Demand`, and the codegen interfaces `Codegen` / `OperationCodegen` / `ScopeCodegen` are present

#### Scenario: Built-in strategies have no forbidden imports
- **WHEN** the import statements of the built-in strategies are inspected
- **THEN** none reference any class in `io.github.joke.percolate.processor.graph.*` or `io.github.joke.percolate.processor.stages.expand.*`

#### Scenario: SPI module has no dependency on annotations or processor
- **WHEN** `spi/build.gradle` is inspected
- **THEN** it declares neither `project(':annotations')` nor `project(':processor')` on any `compile` / `implementation` / `api` configuration
- **AND** its only non-JDK `api` dependency is `project(':percolate-javapoet')`, and it declares no dependency on `com.palantir.javapoet:javapoet`

### Requirement: ExpansionStrategy has two questions and no priority

`ExpansionStrategy` SHALL declare exactly two methods, `expand(ProduceDemand, ResolveCtx)` and `descend(DescendDemand, ResolveCtx)`. Both SHALL return `Stream<Offer>` and SHALL be empty by default. A strategy SHALL override exactly one of them, decide only from its demand, and not read the graph. A strategy SHALL state a preference only as the weight of its own Operation.

#### Scenario: ExpansionStrategy with no match returns empty
- **WHEN** an implementor decides nothing applies to the demand
- **THEN** the overridden method returns `Stream.empty()` and does not throw

#### Scenario: A strategy overrides exactly one method
- **WHEN** a producer strategy and an accessor strategy are inspected
- **THEN** the producer overrides `expand`, the accessor overrides `descend`, and each leaves the other method empty

#### Scenario: No priority exists
- **WHEN** the interface is inspected
- **THEN** it declares no `priority()` method

#### Scenario: Both questions carry the same answer shape
- **WHEN** the two method signatures are compared
- **THEN** both return `Stream<Offer>`, so an accessor can refuse through the same channel as a producer

### Requirement: Strategies are discovered through one ServiceLoader call

Percolate SHALL discover all strategies, built-in and third-party, with one `ServiceLoader<ExpansionStrategy>` call, and SHALL provide them as one unmodifiable `@Singleton` list. A built-in strategy SHALL register with `@AutoService(ExpansionStrategy.class)`. The `processor` module SHALL declare `strategies-builtin` as `runtimeOnly`.

#### Scenario: built-ins are annotated AutoService(ExpansionStrategy)
- **WHEN** the source of any built-in strategy is inspected
- **THEN** the class carries `@AutoService(ExpansionStrategy.class)`

#### Scenario: User strategy registered via META-INF/services is discovered
- **WHEN** a JAR on the annotation-processor classpath registers a user class for `ExpansionStrategy` in `META-INF/services`
- **THEN** the provided list contains the user class

#### Scenario: ServiceLoader is invoked once via the singleton provider
- **WHEN** the provider is consulted for more than one mapper
- **THEN** `ServiceLoader.load(ExpansionStrategy.class, ...)` is invoked exactly once and its result is shared

#### Scenario: Processor declares strategies-builtin as runtimeOnly
- **WHEN** `processor/build.gradle` is inspected
- **THEN** it declares `runtimeOnly project(':strategies-builtin')`, and no `compile`, `implementation` or `api` configuration mentions `:strategies-builtin`

### Requirement: The order of the strategies has no effect on the plan

The strategy list SHALL be sorted by the ascending class name, so that the output is repeatable. The order SHALL NOT have an effect on the selected plan, and no kind of strategy SHALL run before a different kind.

#### Scenario: Provided strategy list is one sorted list
- **WHEN** Dagger provides the `List<ExpansionStrategy>` for a round
- **THEN** the list contains every registered strategy, sorted by ascending `getClass().getName()`

#### Scenario: A reversed list gives the same code
- **WHEN** a mapper is compiled with the list in the opposite order
- **THEN** the generated code is identical

### Requirement: A weight leaves room between two steps

`Weights.STEP` SHALL equal `1000`, and each other step constant SHALL be a multiple of it. `Weights.TIE_BREAK` SHALL equal `10`. A strategy SHALL add it to the worse one of two routes that need the same number of steps. It SHALL NOT make a longer route win.

#### Scenario: A tie-break does not cause a detour
- **WHEN** a route of one step carries one `TIE_BREAK` and a different route has two steps
- **THEN** the route of one step wins

### Requirement: A strategy can ask for one argument

`Port.argument(type, nullness)` SHALL create a sub-target port for the one value that a binding gives to an Operation, for example the source of a binding with a `defaultValue`. The engine SHALL NOT show the name of the argument in a diagnostic, and the declared children of a demand SHALL NOT contain it.

#### Scenario: The argument is not a declared child
- **WHEN** a binding declares a `defaultValue` for a target without children
- **THEN** the demand for the target has no declared children

### Requirement: Directive type

The `percolate-spi` module SHALL define a `io.github.joke.percolate.spi.Directive` type that exposes the
author-declared configuration in effect at a demand WITHOUT exposing raw compiler internals as the primary
surface. `Directive` SHALL expose exactly two things:

- **`sourcePath()`** — the structural source path the engine walks, as ordered segments, empty when none;
- **`inputs()`** — every other author-declared configuration value, as an ordered list of `DirectiveInput`.

A `DirectiveInput` SHALL carry a `key()` (the name under which a reader declared it), an optional scalar
`value()`, optional named `member(String)` accessors for a structured input, and a `subject()` — an **opaque**
position handle (see `strategy-refusals`). Convenience lookups by key MAY be provided.

The core SHALL NOT enumerate, name, or interpret any key. A strategy reads the keys it owns; a key it does not
recognise is simply not read. Adding a configuration member SHALL require no change to `Directive`, to the
engine, or to any core stage.

#### Scenario: Directive hides compiler internals
- **WHEN** the `Directive` type is inspected
- **THEN** its public accessors expose configuration through `Directive`'s own surface
- **AND** a strategy reading the source path or a declared input does not require importing `javax.lang.model` annotation-mirror types

#### Scenario: Directive exposes a present scalar input
- **WHEN** a strategy reads the input keyed `constant` from a directive declared by `@Map(target = "status", constant = "ACTIVE")`
- **THEN** it observes an input present with the value `"ACTIVE"`

#### Scenario: Directive reports an unwritten member as absent
- **WHEN** a strategy looks up the input keyed `defaultValue` on a directive declared by `@Map(target = "x", source = "in.x")`
- **THEN** no such input is present

#### Scenario: Directive reports an empty-string input as present
- **WHEN** a strategy reads the input keyed `constant` from a directive declared by `@Map(target = "note", constant = "")`
- **THEN** it observes an input present with the empty string as its value, not absent

#### Scenario: Directive exposes a structured input's members
- **WHEN** a strategy reads an input keyed `mapEnum` declared from `@MapEnum(source = "NEW", target = "CREATED")`
- **THEN** it reads `source` as `"NEW"` and `target` as `"CREATED"` through that input's member accessors

#### Scenario: Every input carries a position handle
- **WHEN** a strategy reads any `DirectiveInput`
- **THEN** it can obtain that input's `Subject` and pass it into a refusal, without being able to inspect the underlying element or annotation value

#### Scenario: The core names no key
- **WHEN** the `processor` module's sources are searched for directive key literals
- **THEN** no core class declares or compares against a configuration key name

### Requirement: OperationSpec carries consumed option keys

An `OperationSpec` SHALL carry a set of **consumed directive inputs** — the `DirectiveInput`s the emitting
strategy read to produce it. The set SHALL be **additive and optional**: existing factory entry points that
build a production without inputs SHALL remain source-compatible and yield an empty consumed set. The set is a
neutral structural fact recorded by the strategy that read the input; the processor unions it over the winning
plan to diagnose any declared-but-unconsumed input (see the `directive-options` capability). Consumption SHALL
be recorded **per input**, so one entry of a repeated structured input can be consumed while another is not.
Strategies stay myopic and receive no graph access.

#### Scenario: A production that read an input records it
- **WHEN** a temporal format strategy produces a value by reading the input keyed `format`
- **THEN** the resulting `OperationSpec` carries that `DirectiveInput` among its consumed inputs

#### Scenario: A production that read no input has an empty consumed set
- **WHEN** `WidenPrimitive` produces an `int → long` widening spec
- **THEN** the resulting `OperationSpec` carries an empty consumed set

#### Scenario: Consumption is per entry of a repeated input
- **WHEN** two `@MapEnum` entries are declared and the strategy can use only one
- **THEN** the emitted spec records exactly the used entry as consumed, leaving the other unconsumed

### Requirement: OperationSpec may request a deduplicated class member

An `OperationSpec` MAY declare one or more **member requests**, each describing a class-level member the generated mapper needs plus a way to reference it from the operation's codegen. `MemberRequest` SHALL be a **pseudo-sealed** base exposing only a content **dedup key** through `getDedupKey()`, with exactly two leaves reached through two static factories. It SHALL be an abstract class with a package-private constructor rather than an interface, so membership is pinned to those two leaves — the same Java 11 closed-hierarchy convention `Offer` and `PortType` already follow, and the reason the generate stage may walk the shape structurally:

- `MemberRequest.field(TypeName, CodeBlock, String)` — a field, described by its type, its initializer, and its dedup key.
- `MemberRequest.method(String, TypeName, List<Parameter>, CodeBlock, String)` — a method, described by a **name hint**, its return type, its ordered parameter list, its body, and its dedup key. Each parameter carries a type and a name. The hint seeds the class-scope name allocation; the stage still owns the final name, so a hint that collides is disambiguated rather than honoured verbatim. Without it the stage would have to invent a method name from the return type, which reads poorly and would put naming vocabulary in the engine.

The request SHALL be **additive and optional**: a spec that needs only an inline expression declares none. The code-generation stage SHALL deduplicate member requests by their dedup key across all method bodies and emit each distinct member once (see the `code-generation` capability). A strategy that needs an inline (non-shared) value SHALL declare no member request and render it inline instead — this is how a thread-unsafe formatter stays per-call.

A method request lets a strategy emit a statement sequence without a composable statement shape in the SPI: the statements live in the requested member and the operation still renders one expression. The code-generation stage SHALL dispatch on the kind the strategy declared and SHALL NOT select a kind of its own, in the same way `OperationCodegen` and `BodyCodegen` coexist.

#### Scenario: A strategy requests a shared field member
- **WHEN** a `java.time` format strategy produces a value using a shared `DateTimeFormatter`
- **THEN** the emitted `OperationSpec` declares `MemberRequest.field` whose type is `DateTimeFormatter`, whose initializer is `DateTimeFormatter.ofPattern("…")`, and whose codegen references the member

#### Scenario: A strategy requests a method member
- **WHEN** an assembly strategy produces a value through a statement sequence
- **THEN** the emitted `OperationSpec` declares `MemberRequest.method` carrying the name hint, the return type, the ordered parameters, and the body
- **AND** its `OperationCodegen` renders one call to that member

#### Scenario: A strategy that inlines requests no member
- **WHEN** a legacy-`Date` format strategy produces a value using a per-call `SimpleDateFormat`
- **THEN** the emitted `OperationSpec` declares no member request and renders `new SimpleDateFormat("…")` inline

#### Scenario: A colliding name hint is disambiguated rather than honoured
- **WHEN** two method requests under distinct dedup keys carry the same name hint
- **THEN** each is emitted, and the code-generation stage allocates them distinct names

#### Scenario: Both kinds share one dedup namespace
- **WHEN** a field request and a method request declare the same dedup key
- **THEN** the code-generation stage reports the conflict, as it does for two conflicting requests of one kind

### Requirement: Strategy author mixins

The `percolate-spi` module SHALL provide the abstract `Container` base for declaring a container in one class, plus archetype convenience bases for the recurring target-driven shapes — `Conversion` (a unary `target ← input` conversion) and `Accessor` (a directive-pinned source-path-segment accessor) — all on the single uniform `ExpansionStrategy.expand` surface. The `Container` base SHALL implement **both** `ExpansionStrategy` (its kind-local target-driven ops) and `SourceProjection` (projecting its kind to its own intermediate), so a container author still writes a single class. There SHALL be **no candidate-iterating mixin**: the former `CombinatorialMatch` (whose default `expand` iterated `demand.candidates()` and delegated to a per-`(from,to)` method) is removed, because the engine, not the strategy, sources inputs. A container declares its type predicate, element extractor, kind-local operation snippets, and its functor-lift `map` over its own intermediate; the base emits target-driven `OperationSpec`s (the lift carrying a type-variable input port). The `Conversion` base wires each author-declared input into a one-port `OperationSpec`; the `Accessor` base reads the pinned segment and parent type and wires the one-port accessor `OperationSpec`.

#### Scenario: No candidate-iterating mixin exists
- **WHEN** the `io.github.joke.percolate.spi` package is inspected
- **THEN** there is no `CombinatorialMatch` (or any mixin whose default `expand` iterates `demand.candidates()`)

#### Scenario: A container is authored on the uniform surface
- **WHEN** a developer declares a container
- **THEN** it extends `Container`, supplying `matches`/`element`, its kind-local snippets, and its functor-lift `map`, and it reads no candidates

#### Scenario: A conversion or accessor is authored on its archetype base
- **WHEN** a developer declares a unary conversion or a source accessor
- **THEN** it extends `Conversion` (supplying the input-typed conversion steps) or `Accessor` (supplying the member match for the pinned segment), and the base wires the one-port `OperationSpec` — the author reads no candidates

### Requirement: Built-in strategies bind to ExpansionStrategy

Every built-in strategy (`ConstructorCall`, `DirectAssign`, `MethodCallBridge`, the four builder strategies `FluentBuilder` / `ProtobufBuilder` / `WithBuilder` / `SideLocatedBuilder`, the container strategies, and the `Getter` / `Method` / `Field` path resolvers) SHALL implement `ExpansionStrategy` (directly or via a base — `Container` / `Conversion` / `Accessor`) and SHALL register via `@AutoService(ExpansionStrategy.class)`. Their generated code (the codegen each emits) is unchanged; only the SPI binding and result type change.

`DirectAssign` SHALL be target-driven: for any demand, except one for a container that percolate copies (see `container-expansion`), it emits a single identity `OperationSpec` (label `assign`, weight `Weights.NOOP`) whose lone port is **reuse-only** and nullness-transparent to the demand — the driver binds an in-scope source that fits the demand, or the operation does not apply (it is never minted). It reads no candidate. The zero-cost identity Operation flows the bound source value through; a round-trip that reuses a downstream Value closes a cycle the cost-extraction fold never chooses.

#### Scenario: built-ins register under the unified service type
- **WHEN** the source of any built-in strategy in `strategies-builtin/` is inspected
- **THEN** it carries `@AutoService(ExpansionStrategy.class)`
- **AND** it implements `ExpansionStrategy` directly or through a base

#### Scenario: The builder strategies bind like every other built-in
- **WHEN** the sources of `FluentBuilder`, `ProtobufBuilder`, `WithBuilder`, and `SideLocatedBuilder` are inspected
- **THEN** each implements `ExpansionStrategy` directly and carries `@AutoService(ExpansionStrategy.class)`

#### Scenario: DirectAssign emits a zero-cost reuse-only identity for the demand
- **WHEN** `DirectAssign.expand` processes a demand for a type that percolate does not copy
- **THEN** it emits one `OperationSpec` of weight `Weights.NOOP` with a single reuse-only port carrying the demanded type and nullness
- **AND** the driver binds an in-scope source that fits to that port, or the operation does not apply

#### Scenario: DirectAssign makes no offer for a copied container
- **WHEN** `DirectAssign.expand` processes a demand for a `List`, `Set`, `Collection`, `Map` or an array
- **THEN** it makes no offer, and the strategy for the copy makes one with a non-null port

### Requirement: ResolveCtx is the narrow type-query seam

The percolate-spi module SHALL define `io.github.joke.percolate.spi.ResolveCtx` as a single narrow,
mockable **type-query seam**: beyond `callableMethods()` and the generic `option(String)` lookup, it exposes the
purpose-built type and member-reflection questions the engine and strategies actually ask — realised as ~35
methods, not the originally-measured ~13, once type-algebra (`isSameType`/`isAssignable`/`erasure`/`isPrimitive`/
`isArray`/`isDeclared`/`typeArgument`/`typeArgumentCount`/`declaredType`/`arrayType`/`boxed`/
`unboxed`/`simpleName`/`qualifiedName`/…), higher-level container/type predicates (`isList`/`isSet`/
`isOptional`/`isStream`/`isCollection`/`isIterable`/`isEnum`/`isReferenceType`/`isType`/`typeElementNamed`),
and member reflection (`membersOf`/`isField`/`isMethod`/`isConstructor`/`isPrivate`/`isStatic`/
`superclassOf`) are all counted. It SHALL NOT expose `typeSpace()`, `mapperType()`, or `currentMethod()`,
nor any second model of the type system (a type use only carries the type of the compiler and its nullness), nor any reference to `MapperGraph`, `Edge`, `Node`, `EdgeKind`,
`MapperStep`, or any other type from `processor.graph` or `processor.stages.*`. It SHALL NOT expose a
feature-named processor-option accessor; `configuredTimeZone()` is removed in favour of `option(String)`.

`ResolveCtx` SHALL still declare `types()`/`elements()` — this is a **deliberate delegation seam**, not an
oversight: the production real-javac implementation (`CompileResolveCtx`) answers every seam question by
delegating through them, so a single `Types`/`Elements` pair supplies the whole surface for free. No
**test** constructs a `ResolveCtx` over a `Types`/`Elements` pair any more — `ResolveCtxBuilder` is deleted
and the `strategies-builtin` unit specs mock the seam directly (change `cutover-strategies-to-mock-seam`).
Engine and strategy *production* code SHALL NOT call `types()`/`elements()` directly — every type question
routes through the seam methods above instead — and the architecture suite confines the accessors' own
`javax.lang.model.util` imports to the `ResolveCtx` interface plus the enumerated boundary packages (see
`module-boundaries`). Removing `types()`/`elements()` from the interface entirely (so the production impl
overrides each seam method directly) is a separate later phase, out of scope here.

A method that returns a type SHALL return another opaque token (see "TypeMirror is an opaque pass-through
token"). `callableMethods()` SHALL return the per-mapper index produced by the discovery stage. The
`ResolveCtx` SHALL be constructed **per mapper**, binding its `callableMethods` at construction time; the
processor SHALL NOT use a `ThreadLocal` to back any accessor.

The production implementation (`CompileResolveCtx`) SHALL be the **only** engine-side type code that
touches real javac to answer a seam question — it delegates each seam method to `Types`/`Elements`. A
strategy author SHALL be able to write a complete strategy by importing only
`io.github.joke.percolate.spi.*`, `io.github.joke.percolate.javapoet.*`, and JDK types — **no `javax.lang.model` import
is needed to ask a type question** (though a strategy MAY still hold a `TypeMirror`/`Element` value as an
opaque token without importing `Types`/`Elements`).

#### Scenario: The seam answers a type question without exposing Types or Elements to callers
- **WHEN** a strategy calls `ctx.isSameType(a, b)` or `ctx.typeArgumentCount(t)`
- **THEN** the seam returns the answer (a `boolean`, an `int`, or another opaque token) without the caller
  needing to call `types()`/`elements()` itself

#### Scenario: types()/elements() remain only as the production-impl delegation seam
- **WHEN** the `ResolveCtx` interface is inspected
- **THEN** it still declares `types()` and `elements()`, and it declares no `typeSpace()`, `mapperType()`,
  or `currentMethod()` method, and no method returning a `processor.graph` or `processor.stages.*` type
- **AND** no engine or strategy production class other than `CompileResolveCtx` calls `types()`/`elements()`
  directly to answer a type question
- **AND** no test constructs a `ResolveCtx` over a `Types`/`Elements` pair (`ResolveCtxBuilder` does not exist)

#### Scenario: The seam carries no feature-named option accessor
- **WHEN** the `ResolveCtx` interface is inspected
- **THEN** it declares `option(String)` and no `configuredTimeZone()` method

#### Scenario: A type-returning question yields an opaque token
- **WHEN** a strategy calls `ctx.typeArgument(t, 0)` on a declared `List<String>` token
- **THEN** it receives a `TypeMirror` token it passes back to the seam or to codegen emission, without interrogating it directly

#### Scenario: The seam provides the callable-method index
- **WHEN** `resolveCtx.callableMethods()` is invoked
- **THEN** it returns the `CallableMethods` instance produced by the discovery stage for the current mapper

#### Scenario: Only the production impl touches javac to answer a seam question
- **WHEN** the source of `CompileResolveCtx` is inspected
- **THEN** each seam method delegates to `Types`/`Elements`
- **AND** no other engine or strategy class imports `javax.lang.model.util` to answer a type question

#### Scenario: No ThreadLocal backs ResolveCtx
- **WHEN** the `ProcessorModule` source is inspected
- **THEN** no `ThreadLocal` is used to supply any `ResolveCtx` value; `callableMethods` is bound when
  the per-mapper `ResolveCtx` is constructed

### Requirement: TypeMirror is an opaque pass-through token

Engine and strategy code SHALL treat every `javax.lang.model.type.TypeMirror` (and `Element`) it handles as
an **opaque pass-through token**: it MAY hold one, store it in an `OperationSpec`/`Port`, and hand it back to
the `ResolveCtx` seam or to codegen emission, but SHALL NOT invoke a `TypeMirror`/`Element` method on it
(`getKind`, `getTypeArguments`, a cast to `DeclaredType`, …) and SHALL NOT call `Types`/`Elements` directly.
Consequently a unit test's mocked `ResolveCtx` never stubs a method **on** a `TypeMirror`; the mirror is a
never-stubbed opaque token, exactly as `ValidateNoDuplicateTargetsStageSpec` treats the `javax.lang.model`
values it passes through.

This is the default, not an absolute: design (`type-query-seam`) documents a small number of deliberate,
narrow exceptions that read `.getKind()`/cast a `TypeMirror` or `Element` directly with zero
`Types`/`Elements` involvement — `LiteralCoercion` (a static utility with no `ResolveCtx` in reach), the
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
- **UNLESS** it is one of the documented single-hop exceptions (`LiteralCoercion`, `Labels`/`DotRenderer`, `ValidateSourceParametersStage`)

#### Scenario: A mocked ResolveCtx passes mirrors as never-stubbed tokens
- **WHEN** a unit test drives a strategy or stage with a mocked `ResolveCtx`
- **THEN** the `TypeMirror` values handed in are plain tokens with no stubbed interactions, and the test stubs only seam methods

### Requirement: Weights.METHOD constant

The percolate-spi module SHALL expose a constant `METHOD` on `io.github.joke.percolate.spi.Weights`, the weight of a call of a method that the author wrote. `Weights.METHOD` SHALL equal `Weights.STEP - Weights.TIE_BREAK`, so such a method wins over one built-in conversion step and never over a shorter route.

#### Scenario: Weights.METHOD exists and is positive
- **WHEN** the source of `Weights` is inspected
- **THEN** the class declares a public static final int `METHOD`
- **AND** `Weights.METHOD > 0`

#### Scenario: A method wins over a built-in conversion
- **WHEN** a mapper has `default LocalDateTime own(Instant i)`, and an `Instant` source feeds a `LocalDateTime` slot
- **THEN** the generated code calls `own`

### Requirement: Weights.CONTAINER constant

The percolate-spi module SHALL expose a constant `CONTAINER` (a positive `int`) on `io.github.joke.percolate.spi.Weights` representing the base cost of a container-shaped hop. `Weights.CONTAINER` SHALL equal two steps, so it is heavier than `Weights.STEP` and `Weights.METHOD` and cheaper than `Weights.EXPENSIVE` (three steps). The container built-in strategies (`OptionalContainer`, `ListContainer`, `SetContainer`, `ArrayContainer` — extending the single `Container` base, with `CollectionContainer` as a shared collection base) SHALL use this constant as the base `weight` of the container `OperationSpec`s they emit.

#### Scenario: Weights.CONTAINER exists and is positive
- **WHEN** the source of `Weights` is inspected
- **THEN** the class declares a public static final int `CONTAINER`
- **AND** `Weights.CONTAINER > 0`

#### Scenario: Weights.CONTAINER value
- **WHEN** `Weights.CONTAINER` is read
- **THEN** the value is `2000`

### Requirement: Built-in service registration smoke spec

The `percolate-strategies-builtin` module SHALL contain a Spock specification at `strategies-builtin/src/test/groovy/io/github/joke/percolate/spi/builtins/BuiltinServiceRegistrationSpec.groovy` that asserts the cross-module contract: when `percolate-strategies-builtin` is on the classpath, `ServiceLoader.load(ExpansionStrategy.class)` discovers exactly the expected built-in classes. There is a **single** strategy SPI interface (`ExpansionStrategy`); there is no separate `Bridge` / `GroupTarget` / `PathSegmentResolver` registration.

The spec SHALL assert that `ServiceLoader.load(ExpansionStrategy.class)` discovers, at minimum, the shipped built-ins: `DirectAssign`, `MethodCallBridge`, `ConstructorCall`, `FluentBuilder`, `ProtobufBuilder`, `WithBuilder`, `SideLocatedBuilder`, `WidenPrimitive`, `PrimitiveWrapperConversion`, `ConstantValue`, `NullnessCrossing`, `OptionalContainer`, `ListContainer`, `SetContainer`, `ArrayContainer`, `GetterPathResolver`, `FieldPathResolver`, and `MethodPathResolver`.

The spec SHALL additionally assert that superseded classes (the per-operation container bridges such as `OptionalUnwrap`, `SetCollect`, `ListCollect`, `ListWrap`, `IterableUnwrap`; the former `GetterRead` and `RecordPathResolver`; and the separate `DefaultValue` strategy folded into `NullnessCrossing`) are NOT discovered.

The spec SHALL be tagged `@spock.lang.Tag('unit')` and SHALL NOT invoke `ExpansionHarness` or any expansion-pipeline code. Its sole concern is verifying that the `META-INF/services/...` files generated by `auto-service` correctly register the strategy classes under `ExpansionStrategy`.

#### Scenario: ServiceLoader discovers all expected ExpansionStrategy builtins
- **WHEN** `ServiceLoader.load(ExpansionStrategy.class)` is invoked from `BuiltinServiceRegistrationSpec`
- **THEN** the returned classes contain, as a subset, `DirectAssign`, `MethodCallBridge`, `ConstructorCall`, `FluentBuilder`, `ProtobufBuilder`, `WithBuilder`, `SideLocatedBuilder`, `WidenPrimitive`, `PrimitiveWrapperConversion`, `ConstantValue`, `NullnessCrossing`, `OptionalContainer`, `ListContainer`, `SetContainer`, `ArrayContainer`, `GetterPathResolver`, `FieldPathResolver`, and `MethodPathResolver`

#### Scenario: Superseded builtins are absent
- **WHEN** the discovered `ExpansionStrategy` set is inspected
- **THEN** it contains no class named `IterableUnwrap`, `OptionalUnwrap`, `SetCollect`, `ListCollect`, `ListWrap`, `GetterRead`, `RecordPathResolver`, or `DefaultValue`

#### Scenario: Spec does not depend on the expansion pipeline
- **WHEN** the source of `BuiltinServiceRegistrationSpec` is inspected
- **THEN** no import references `io.github.joke.percolate.processor.*`
- **AND** no invocation of `ExpansionHarness`, `ExpandStage`, or `ProcessorModule` appears

### Requirement: OperationSpec result type

A strategy match SHALL produce an `OperationSpec`: a **required, human-readable `label`** describing
the production, the operation's codegen, its weight, its ordered port signature (per port: name
and declared type use), the type use of the produced output, optionally
a child-scope declaration (container element mapping: element-in and element-out types), and
**optionally a neutral call-target identity** — the `MethodCandidate` (method and receiver) that a
method-call production invokes. The `label` SHALL be a fully-typed description the strategy composes from its match (e.g.
`int→long`, `new Address(int, String)`, `getStreet()`, `"ACTIVE"`, `map`); conversions SHALL use the
glyph arrow `→`. The call-target field SHALL be **additive and optional**: existing factory entry
points that build a production without one SHALL remain source-compatible, and a production that is
not a method call SHALL carry no call target. The call target is a **neutral structural fact** ("this
op calls this method on this receiver"), recorded by a method-call strategy from identity it already holds — never a
"self-call" marker, which would require a strategy to know the method-under-generation (it cannot:
the demand context exposes no current method). Interpreting the fact (self-call vs delegation) is the
driver's concern, where the `MethodScope` is known. The spec is plain data; the driver turns it into
one atomic `AddOperation` delta. Strategies receive no graph access and stay myopic.

#### Scenario: Spec is plain data
- **WHEN** a strategy returns an `OperationSpec`
- **THEN** it contains a label, codegen, weight, ports, output typing, optional child-scope
  declaration, and an optional call-target identity, and exposes no graph or engine surface

#### Scenario: Label is a typed production description
- **WHEN** `WidenPrimitive` produces an `int`-to-`long` widening spec
- **THEN** the spec's `label` is `int→long` (using the glyph arrow), not a codegen class name

#### Scenario: A method-call production records its call target
- **WHEN** the method-call strategy produces the demanded type by calling a single-argument method
- **THEN** the resulting `OperationSpec` carries that method's `MethodCandidate`, including its receiver, as its call target, so the driver can apply the binding-time self-call rule without inspecting the `label`

#### Scenario: A non-method production carries no call target
- **WHEN** a conversion, accessor, constant, constructor, wrap, iterate, collect, or element-map spec is produced
- **THEN** the resulting `OperationSpec` carries no call target (the field is absent)

#### Scenario: Codegen render contract survives
- **WHEN** an Operation's codegen renders
- **THEN** it implements `render(IncomingValues)` with incoming values keyed by port name

### Requirement: Codegen surface omits VarNames and LoopContainerCodegen

The `io.github.joke.percolate.spi` codegen surface SHALL NOT declare a `VarNames` type or a
`LoopContainerCodegen` type. `OperationCodegen.render` SHALL take only `IncomingValues`; there SHALL
be no `VarNames` parameter threaded through the render contract. The `Codegen` marker and its
`OperationCodegen` (scalar `render`) / `ScopeCodegen` (`weave`) split are retained.

#### Scenario: VarNames does not exist in the SPI
- **WHEN** the `io.github.joke.percolate.spi` package is inspected
- **THEN** no `VarNames` type exists, and no `render` signature references it

#### Scenario: LoopContainerCodegen does not exist
- **WHEN** the `io.github.joke.percolate.spi` package is inspected
- **THEN** no `LoopContainerCodegen` type exists

### Requirement: Demand decision context

The demand context SHALL come in two shapes, matching the two strategy questions. Both SHALL extend a common
`Demand` exposing the `Directive` in effect:

- a **produce demand** (`ProduceDemand`, handed to `expand`) additionally exposing: the demanded Value's type
  use; the declared bindings at the current target level (for assembly); its one declared source; if it is an
  element of a container; and the declared target in words, for the text of a refusal. The words SHALL be empty for an intermediate value of a
  conversion, because the author did not declare its type and its nullness.
- a **descend demand** (`DescendDemand`, handed to `descend`) additionally exposing: the concrete **parent
  type** (and nullness) being descended and the single source-path **segment** to resolve. It SHALL NOT pun the
  parent as a "target type": the produced output type is the strategy's answer, not a field of the demand.

The `Directive` a descend demand carries SHALL be the directive of the **binding whose source path is being
walked** — not a per-segment directive. Neither shape SHALL expose a candidate snapshot of in-scope source
Values (the engine sources inputs and grounds type-variable ports by matching), nor the graph, nor any handle to
traverse it.

#### Scenario: Assembly reads the goal spec from the produce demand
- **WHEN** `ConstructorCall` matches a produce demand
- **THEN** it reads the declared-children name set from the demand, not from a group

#### Scenario: A descend demand carries the parent type and segment, not a target pun
- **WHEN** `GetterPathResolver` is handed a descend demand for segment `name` on parent `Person`
- **THEN** it reads `Person` as the parent type and `name` as the segment, and its emitted output type is the
  accessor's return type — the demand carries no `targetType()` standing in for the parent

#### Scenario: An accessor reads the walked binding's directive
- **WHEN** an accessor is handed a descend demand for a segment of the source path declared by a binding
- **THEN** `directive()` returns that binding's directive, identical to the one the binding's produce demand carries

#### Scenario: Neither demand shape exposes candidates
- **WHEN** a strategy inspects its demand
- **THEN** there is no `candidates()` accessor; it cannot enumerate in-scope source Values

#### Scenario: A refusal names the declared target
- **WHEN** a strategy refuses a demand for the slot `name` of the method `map(User)`
- **THEN** the demand gives the words `the target 'name' in map(…)`, and the strategy reads no location and no method

#### Scenario: An element of a container
- **WHEN** a strategy inspects the demand for an element in the mapping of a list
- **THEN** the demand says that it is an element, and a demand for a property of the return value does not

#### Scenario: An intermediate value has no declared target
- **WHEN** a strategy inspects the demand for the `Stream<B>` of a `List<B>` slot
- **THEN** the demand gives no words for the target

### Requirement: Nullness handling and source accessors are strategies

The default for an absent value, the null-safe mapping and the source accessors SHALL be ordinary `ExpansionStrategy` implementations, registered through the `ServiceLoader`. The first two SHALL answer a produce demand and read only that demand. An accessor SHALL answer a descend demand with one unary Operation for one segment, and SHALL NOT demand a shallower segment again.

#### Scenario: The nullness strategies are service-loadable
- **WHEN** `ServiceLoader.load(ExpansionStrategy.class)` is enumerated
- **THEN** it contains the strategy for defaults and the strategy for the null-safe mapping

#### Scenario: A default accepts a produced value
- **WHEN** no in-scope source has the demanded type, an operation can produce it as `NULLABLE`, and a default is declared
- **THEN** the default consumes the result of that operation

#### Scenario: An accessor descends from an already-landed parent
- **WHEN** the driver descends the `street` segment with the `p.address` `Value` already landed
- **THEN** an accessor strategy emits the `getStreet()` Operation from the landed `address` parent, and demands no parent segment again

### Requirement: The produce demand shows its one declared source

`ProduceDemand` SHALL give the type use of the one source that the demand can use, or nothing if it has no source. If a path has several source values, the strategy SHALL be asked one time for each of them. It SHALL NOT give a list, a `Value` or access to the graph. A strategy MAY use it to decide what it offers. The engine SHALL still connect each port.

#### Scenario: A declared path
- **WHEN** a binding has the source `s.u.a`
- **THEN** the demand gives the type and the nullness of the value of that path

#### Scenario: The implicit source of a return value
- **WHEN** a method has one parameter without `@Ambient` and no directive binds its return value
- **THEN** the demand of the return value gives the type and the nullness of that parameter

#### Scenario: No source
- **WHEN** a target has a `constant`, a `defaultValue`, or only nested targets below the return value
- **THEN** the demand gives no source

#### Scenario: A path with two accessors
- **WHEN** the path of a binding has a getter and a field with different types
- **THEN** a strategy is asked two times, and each demand gives one source

### Requirement: TypeProbe and Containers forward to the ResolveCtx seam

The `percolate-spi` module SHALL ship two public utilities forwarding onto the `ResolveCtx` type-query seam
(kept as source-compatible surfaces; new call sites SHOULD prefer the `ResolveCtx` methods directly):
`io.github.joke.percolate.spi.TypeProbe` (`asTypeElement`, `isType`, `isEnum`, `simpleName` — each taking a
`ResolveCtx` and delegating to it) and `io.github.joke.percolate.spi.Containers` (`isOptional`/`isStream`/
`isList`/`isSet`/`isCollection`/`isIterable`, each delegating to the corresponding `ResolveCtx` method).
Neither SHALL hold its own FQN/erasure-match logic or any direct `javax.lang.model` type/element/mirror
interrogation — every higher-level question is answered by the seam. Four purely-syntactic `Containers`
accessors — `isArray(TypeMirror)`, `isReferenceType(TypeMirror)`, `typeArgument(TypeMirror, int)`, and
`arrayComponentType(TypeMirror)` — never needed a compiler-backed `ResolveCtx` and keep their original
no-`ResolveCtx` shape, operating on the `TypeMirror`'s own structural shape (`getKind()`, casts) directly.

#### Scenario: Containers delegates directly to the seam
- **WHEN** `Containers.isOptional`/`isStream`/`isList`/`isSet`/`isCollection`/`isIterable` resolve a type
- **THEN** each calls the identically-named `ResolveCtx` method directly (not `TypeProbe.isType`); no FQN/erasure-match logic is re-implemented in `Containers`

#### Scenario: TypeProbe delegates directly to the seam
- **WHEN** `TypeProbe.asTypeElement`/`isType`/`isEnum`/`simpleName` are called
- **THEN** each calls the identically-named `ResolveCtx` method with the same arguments

#### Scenario: The four ctx-free Containers accessors need no ResolveCtx
- **WHEN** `Containers.isArray`, `isReferenceType`, `typeArgument`, or `arrayComponentType` is called
- **THEN** it operates on the `TypeMirror`'s own `getKind()`/structural shape with no `ResolveCtx` parameter

### Requirement: Two strategy questions, both candidate-free and myopic

Every `ExpansionStrategy` SHALL answer one of **two** questions and return `Offer`s: a **produce** question
("what produces this demanded target?", via `expand`) or a **descend** question ("what does reading this segment
off this parent yield?", via `descend`). A producer is distinguished only by what it reads from its produce
demand — the `targetType` (conversions, containers) or the `declaredChildren` (assembly). An accessor reads the
parent type and segment of its descend demand, and MAY read the walked binding's directive. No strategy of
either kind reads a candidate snapshot to decide what to emit; the engine sources every input port. The
element-mapping case that needs a source element type declares a **type-variable port** (see
`polymorphic-conversion`), grounded by the engine, not enumerated by the strategy. These two questions are the
only expansion surfaces; there SHALL be no third, and both keep strategy decisions purely local (no graph, no
candidates).

#### Scenario: Producers and accessors both read no candidates
- **WHEN** any conversion/assembly/container producer or any accessor decides what to emit
- **THEN** it reads only its demand (a produce demand's target/nullness/directive/declared-children, or a descend
  demand's parent type, segment and directive) — never an in-scope candidate list

#### Scenario: Accessors answer the descend question, producers the produce question
- **WHEN** the strategy surface is inspected
- **THEN** conversions, containers, assembly, and nullness crossings answer `expand`; the getter / method / field
  accessors answer `descend`; no strategy answers both

#### Scenario: Refusing is not a third question
- **WHEN** a strategy refuses
- **THEN** it does so within one of the two questions, returning a refusal `Offer` — no separate validation or explanation entry point exists on the interface

### Requirement: Source-facing SourceProjection SPI

The `percolate-spi` module SHALL ship a second author interface, `io.github.joke.percolate.spi.SourceProjection`, parallel to `ExpansionStrategy` and discovered the same way (`ServiceLoader`). Where an `ExpansionStrategy` answers "what produces this **target**?", a `SourceProjection` answers "what other types may this in-scope **source** be viewed as?" — its only effect is to contribute extra grounding-match candidates (design D8). A projection SHALL be consulted **only** to widen grounding-by-match's match set; it SHALL NOT receive or traverse the graph, and it SHALL return an empty stream for a source it does not recognise. The engine SHALL consume the projected types **structurally** (unifying them like any other source type) and SHALL name no container kind.

#### Scenario: A collection source is projected to its element stream
- **WHEN** a `List<X>` source is in scope and a stream container's `SourceProjection` is registered
- **THEN** the projection contributes `Stream<X>`, so a type-variable `Stream<A>` element-map port grounds `A := X` and the concrete `Stream<X>` is produced target-driven by the container's own `iterate`

#### Scenario: An unrecognised source projects nothing
- **WHEN** a `SourceProjection` is handed a source it does not recognise
- **THEN** it returns an empty stream and contributes no grounding candidate (no bridge is invented)

### Requirement: Port declares an explicit sourcing mode

Each `Port` of an `OperationSpec` SHALL declare how the engine binds its feeding `Value` through **two
orthogonal axes**, so the driver dispatches on declared facts and never reconstructs a port's intent from a
name-match or a boolean, and so no axis names a user-facing feature:

- a **selector**, one of `BY_TYPE` (the feeding `Value` must fit the type use of the port)
  or `BY_NAME` (the feeding `Value` is the scope input published under the port's binding name);
- an **on-miss** rule, one of `DECLINE` (the operation does not apply), `MINT` (a fresh `FREE` intermediate of
  the port's type and nullness is minted at the output location and re-demanded) or `REQUIRE` (the port could
  not be sourced and this is an error, reported by the engine in port vocabulary).

`SUBTARGET` remains a distinct third case and is not a selection at all: the engine mints a fresh `FREE` demand
at the child location (the parent target path extended by the port's name) and re-demands it. Assembly
strategies stamp their parameter ports `SUBTARGET`.

Named factories SHALL keep call sites readable: a plainly-constructed concrete port SHALL be `BY_TYPE` + `MINT`
(the former `REUSE_OR_MINT` default, so existing concrete-port construction is source-unaffected); a reuse-only
port SHALL be `BY_TYPE` + `DECLINE`; a by-name port SHALL be `BY_NAME` + `REQUIRE` and SHALL carry a non-empty
binding name. A port SHALL NOT carry a field that is meaningless for its selector.

A strategy SHALL choose a port's axes as a purely local decision; they carry **no** graph or candidate access,
and the engine — not the strategy — owns the child location, the scope's named inputs, and every graph mutation.
Each axis SHALL remain **extensible**: a further selector or on-miss rule SHALL be addable without changing the
existing ones or the strategies that declare them.

#### Scenario: An assembly port is a sub-target
- **WHEN** `ConstructorCall` emits a constructor parameter port
- **THEN** the port is a `SUBTARGET` port, and the engine mints a child-target demand at the parent path extended by the port name

#### Scenario: A reuse-only port declines on a miss
- **WHEN** `DirectAssign`, a nullness crossing, or a container `unwrap` emits its consuming input port
- **THEN** the port is `BY_TYPE` with on-miss `DECLINE`, and the engine binds an in-scope source or the Operation does not apply (never minted)

#### Scenario: A default conversion port mints on a miss
- **WHEN** a unary conversion (e.g. `int→long`) emits its value port without specifying axes
- **THEN** the port is `BY_TYPE` with on-miss `MINT`, and the engine binds an in-scope source or mints a fresh intermediate at the output location

#### Scenario: A by-name port names its binding and requires it
- **WHEN** `MethodCallBridge` emits the port for a candidate parameter published under the binding name `order`
- **THEN** the port is `BY_NAME` with on-miss `REQUIRE` and carries the binding name `"order"`
- **AND** the engine, not the strategy, resolves that name against the enclosing scope's named inputs

#### Scenario: No port carries a field meaningless for its selector
- **WHEN** a `BY_TYPE` port is inspected
- **THEN** it exposes no binding-name field standing empty

#### Scenario: The axes name no feature
- **WHEN** the selector and on-miss values are enumerated
- **THEN** none of them names an annotation, a strategy, or a user-facing feature

### Requirement: BodyCodegen complete-body codegen shape

The `io.github.joke.percolate.spi` codegen surface SHALL provide a `BodyCodegen` shape, a sibling of
`OperationCodegen`, whose render returns a **complete method body** (a statement sequence, e.g. a classic `switch`
statement, or a single `return` of an expression) rather than a bare inline expression. `BodyCodegen` SHALL be
additive: it does not replace `OperationCodegen`, and the existing `OperationCodegen` (scalar `render`) /
`ScopeCodegen` (`weave`) split is unchanged. A strategy signals that its production renders as a whole body by
supplying a `BodyCodegen`; the engine dispatches on which shape the strategy supplied and makes no code-generation
choice of its own.

#### Scenario: BodyCodegen exists alongside OperationCodegen
- **WHEN** the `io.github.joke.percolate.spi` codegen surface is inspected
- **THEN** it declares `BodyCodegen` returning a complete method body, in addition to `OperationCodegen` and
  `ScopeCodegen`

#### Scenario: A production may carry a BodyCodegen instead of an OperationCodegen
- **WHEN** a strategy produces an `OperationSpec` whose codegen is a `BodyCodegen`
- **THEN** the spec is valid and the engine renders it as a whole body (see `code-generation`)

### Requirement: Source-aware render context for BodyCodegen

A `BodyCodegen` SHALL render against a context that is a **superset of `IncomingValues`** — carrying the same
port-keyed incoming expressions — and that additionally exposes, per port, the **grounded concrete `TypeMirror`**
bound to that port, a `ResolveCtx`, and the target `SourceVersion`. This lets a
conversion whose emitted text depends on the source's shape (e.g. enumerating a source enum's constants) read the
grounded source type and choose its rendering, while remaining myopic: the context exposes only the resolved types
of the operation's own ports, never a graph or candidate-Value snapshot. `OperationCodegen.render` SHALL continue to
receive only `IncomingValues`.

The context SHALL NOT expose a feature-named option accessor. `switchStyle()` is removed; a codegen that needs a
processor option SHALL read it through `resolveCtx().option(key)` and interpret the raw value itself.

#### Scenario: BodyCodegen context surfaces the grounded source type
- **WHEN** a `BodyCodegen` renders for a production whose input port grounded to `MyStatus`
- **THEN** its context returns the grounded `TypeMirror` `MyStatus` for that port, plus a `ResolveCtx` and the
  target `SourceVersion`

#### Scenario: The context carries no feature-named option accessor
- **WHEN** the `BodyCodegen` render context is inspected
- **THEN** it declares no `switchStyle()` method
- **AND** a codegen needing the switch style reads `resolveCtx().option("percolate.switch.style")`

#### Scenario: The context exposes no graph or candidate snapshot
- **WHEN** the `BodyCodegen` render context is inspected
- **THEN** it exposes only the operation's own port expressions and grounded port types, with no in-scope source
  Value snapshot and no engine/graph surface

#### Scenario: OperationCodegen still receives only IncomingValues
- **WHEN** an `OperationCodegen` production renders
- **THEN** its sole render argument remains an `IncomingValues`, unchanged by this capability

### Requirement: Directive keys are declared by their owning strategy

Each strategy that reads a directive input SHALL declare the key it reads as its own constant, in the module
that owns the input's meaning. A key SHALL NOT be declared in the `processor` module, in `Directive`, or in any
core stage.

#### Scenario: A key constant lives with its reader
- **WHEN** the constant for the `format` key is located
- **THEN** it is declared in the temporal strategy that reads it, not in a core class

#### Scenario: A third-party key needs no registration
- **WHEN** a third-party strategy reads an input keyed by a name only it knows
- **THEN** no core registration, enum constant, or spec change is required for that key to travel with the demand

### Requirement: ResolveCtx exposes processor options through one generic keyed lookup

`ResolveCtx` SHALL expose exactly one processor-option accessor, `Optional<String> option(String key)`, returning the raw value declared for `key` in `processingEnv.getOptions()` or empty when the option is unset. It SHALL NOT declare any option accessor named after, or typed for, a particular feature.

`ProcessorOptions` in the `processor` module remains the parsing and validation owner; the seam is only how a strategy reaches a value. A strategy SHALL interpret its own option's raw value — the engine continues to make no code-generation or selection choice from any option.

A strategy or codegen that needs an option value SHALL read it through this lookup. Adding a feature that consumes a processor option SHALL NOT widen the seam.

#### Scenario: A strategy reads its own option by key
- **WHEN** a strategy calls `ctx.option("percolate.construction.preference")` and the option is set to `builder`
- **THEN** the seam returns `Optional.of("builder")`

#### Scenario: An unset option yields empty
- **WHEN** a strategy calls `ctx.option(key)` for a key absent from the compiler options
- **THEN** the seam returns `Optional.empty()`

#### Scenario: The seam declares no feature-named option accessor
- **WHEN** the `ResolveCtx` interface is inspected
- **THEN** `option(String)` is its only processor-option method
- **AND** it declares no `configuredTimeZone()`, no `constructionPreference()`, and no other per-feature option accessor

#### Scenario: A new option-consuming feature does not widen the seam
- **WHEN** a feature that reads a processor option is added
- **THEN** it reads through `option(String)` and adds no method to `ResolveCtx`

### Requirement: A type and its nullness are one value

The SPI SHALL have one immutable value for the use of a type. It SHALL contain the type of the compiler, its nullness, and the same value for each type argument, array component and bound of a wildcard. Ports, operation specs, child scopes, port templates and demands SHALL use this value. No part of the SPI SHALL give a type and its nullness as two values.

#### Scenario: The parts of a type
- **WHEN** a strategy examines the target `List<@Nullable String>` of a null-marked class
- **THEN** the value gives `NON_NULL` for the list and `NULLABLE` for its argument

#### Scenario: Two equal types
- **WHEN** two values have the same type and the same nullness in each part, but one has an annotation and the other one only the mark of its class
- **THEN** the two values are equal

### Requirement: A strategy reads a type at its declaration

The type-query seam SHALL read the nullness of each part of a type, from the type and the element that declares it. A demand SHALL NOT answer questions about nullness, and a strategy SHALL NOT read an annotation to find it.

#### Scenario: A constructor parameter
- **WHEN** a strategy reads the type of a constructor parameter `List<@Nullable B>` of a null-marked class
- **THEN** the element of the result is `NULLABLE`

#### Scenario: A type that a strategy builds
- **WHEN** a strategy makes a `Stream` of the element of the demanded type
- **THEN** the element of the `Stream` has the nullness of the demanded element

### Requirement: The seam answers if a value fits

The type-query seam SHALL answer if one type use fits another one, and SHALL describe a type use as one of its supertypes, with the nullness of each type argument. A strategy SHALL be able to ask both questions without a compiler type.

#### Scenario: A subtype with a nullable element
- **WHEN** a strategy asks for `ArrayList<@Nullable A>` as a `List`
- **THEN** the answer is `List<@Nullable A>`

#### Scenario: A type that is no subtype
- **WHEN** a strategy asks for `Set<A>` as a `List`
- **THEN** there is no answer

### Requirement: A module can declare types whose content is never null

The SPI SHALL have a service that gives the names of types whose type arguments are never `null` (see `nullability`). The processor SHALL find it through the `ServiceLoader`, and SHALL contain no name of such a type.

#### Scenario: The reactor module
- **WHEN** the `reactor` module is on the annotation processor path
- **THEN** the content of a `Flux` and of a `Mono` is non-null, and no class of the processor names these types
