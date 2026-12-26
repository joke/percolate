# Spec Delta

## ADDED Requirements

### Requirement: A strategy answers for one goal

`ExpansionStrategy` SHALL have two questions: which rules solve a goal, and which values one segment of a source path gives. Both SHALL be empty by default. A strategy SHALL decide only from its question and the type seam. It SHALL NOT see other goals, other strategies or the graph.

#### Scenario: A conversion
- **WHEN** a strategy converts a `String` to a `UUID`
- **THEN** it answers a goal with the target `UUID` and names `String` as the type that it needs

#### Scenario: An element type
- **WHEN** a strategy maps the elements of its own container type
- **THEN** it reads the element type from the source of the goal and writes no type variable

### Requirement: A rule states what it needs

A rule SHALL have a label, a weight, its code and its premises. A premise SHALL be one of: the same source as a different type, the source as it is, a function for each element, a function for a present value, an ambient value, or a declared child of the target. A rule SHALL be able to state that it can throw for a valid value.

#### Scenario: A function for each element
- **WHEN** a rule needs a function from `A` to `B` for each element
- **THEN** its code gets a complete lambda or the body for one element

#### Scenario: A rule that can throw
- **WHEN** one rule can throw and a different rule of the goal cannot
- **THEN** the rule that cannot throw is selected, also with a higher weight

### Requirement: A strategy reads one step of a source path

The answer for a segment SHALL contain the type of the value, its nullness, a weight and the code for the access. A strategy SHALL also be able to refuse a segment with a message.

#### Scenario: An own accessor
- **WHEN** a strategy reads the segment `x` of a `Node` with `node.get("x")`
- **THEN** a path through a `Node` works at each depth, also after a nullable step

### Requirement: The strategy is a part of the identity of a rule

Two rules of different strategies SHALL be different, also with the same label, types and weight. An error about a strategy SHALL name its class.

#### Scenario: Two strategies for one container
- **WHEN** a third-party strategy collects a `List` with the same label and weight as the built-in one
- **THEN** the compilation fails with an ambiguity that names both classes, independent of their names

### Requirement: A weight is not negative

A rule or a step with a negative weight SHALL be a compile error that names the strategy.

#### Scenario: A negative weight
- **WHEN** a strategy offers a rule with the weight `-1`
- **THEN** the compilation fails, and the error names the class of the strategy

### Requirement: A rule states the options that it used

A rule SHALL state each option of the binding that has an effect on its code. An option that no rule of the plan states SHALL be reported as unused.

#### Scenario: A format
- **WHEN** a rule for a `String` reads the option `format`
- **THEN** the rule states it, and the option is not reported

### Requirement: A rule can request a member of the generated class

A rule SHALL be able to request a constant, a field or a helper method. Equal requests of one mapper SHALL give one member. The engine SHALL select a free name and give a reference to the code of the rule.

#### Scenario: Two equal formatters
- **WHEN** two properties need the same formatter
- **THEN** the generated class contains one constant for it

### Requirement: BodyCodegen gives a complete method body

The `io.github.joke.percolate.spi` codegen surface SHALL provide a `BodyCodegen` shape, a sibling of `OperationCodegen`, whose render returns a **complete method body** (a statement sequence, for example a classic `switch` statement) rather than an inline expression. A strategy gives such a rule with `Rule.statements`. The engine renders it only at the root of a method; below the root it SHALL fail with a message that names the rule.

#### Scenario: BodyCodegen exists alongside OperationCodegen
- **WHEN** the `io.github.joke.percolate.spi` codegen surface is inspected
- **THEN** it declares `BodyCodegen`, `OperationCodegen` and `ScopeCodegen`

#### Scenario: A rule may carry a BodyCodegen
- **WHEN** a strategy gives a rule with a `BodyCodegen` for the root of a method
- **THEN** the engine renders it as the whole body (see `code-generation`)

### Requirement: The render context of a BodyCodegen

A `BodyCodegen` SHALL render against a context that is a **superset of `IncomingValues`** and that additionally gives the target `SourceVersion`. A codegen whose text depends on the shape of the source (for example the constants of a source enum) SHALL get it from the strategy, which reads `goal.source()` when it makes the rule. `OperationCodegen.render` SHALL continue to receive only `IncomingValues`. The context SHALL NOT give a feature-named option accessor; a strategy reads a processor option with `ResolveCtx.option(key)`.

#### Scenario: The context gives the source version
- **WHEN** a `BodyCodegen` renders
- **THEN** its context gives the incoming expressions and the target `SourceVersion`

#### Scenario: OperationCodegen still receives only IncomingValues
- **WHEN** an `OperationCodegen` renders
- **THEN** its only argument is an `IncomingValues`

### Requirement: Each built-in strategy binds to ExpansionStrategy

Every built-in strategy (`ConstructorCall`, `DirectAssign`, `MethodCallBridge`, the four builder strategies `FluentBuilder` / `ProtobufBuilder` / `WithBuilder` / `SideLocatedBuilder`, the container strategies, and the `Getter` / `Method` / `Field` path resolvers) SHALL implement `ExpansionStrategy` (directly or via a base — `Container` / `Conversion` / `Accessor`) and SHALL register via `@AutoService(ExpansionStrategy.class)`. Their generated code (the codegen each emits) is unchanged; only the SPI binding and result type change.

`DirectAssign` SHALL be target-driven: for any goal, except one for a container that percolate copies (see `container-expansion`), it emits a single identity `Rule` (label `assign`, weight `Weights.NOOP`) whose lone premise is a `source` premise, nullness-transparent to the goal — the engine uses the source as it is if it fits, and else the rule does not apply.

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

### Requirement: Defaults, null-safe mappings and accessors are strategies

The default for an absent value, the null-safe mapping and the source accessors SHALL be ordinary `ExpansionStrategy` implementations, registered through the `ServiceLoader`. The first two SHALL answer `rules` and read only the goal. An accessor SHALL answer `reads` with one `Read` for one segment of one parent.

#### Scenario: The nullness strategies are service-loadable
- **WHEN** `ServiceLoader.load(ExpansionStrategy.class)` is enumerated
- **THEN** it contains the strategy for defaults and the strategy for the null-safe mapping

#### Scenario: A default accepts a produced value
- **WHEN** the source has not the target type, a rule can give it as `NULLABLE`, and a default is declared
- **THEN** the default consumes the result of that rule

#### Scenario: An accessor reads one segment
- **WHEN** the engine reads the `street` segment of `address.street`
- **THEN** an accessor strategy gives one `Read` of `getStreet()` from the type of `address`

## MODIFIED Requirements

### Requirement: SPI package isolation

The percolate-spi Gradle module SHALL ship a package `io.github.joke.percolate.spi` containing exactly the strategy-author surface: two author interfaces (`ExpansionStrategy` and the source-facing `SourceProjection`) plus the `Container` base and the `Conversion` / `Accessor` archetype bases; the immutable question and answer types (`Goal`, `Premise`, `Rule`, `Refusal`, `Read`, `Answer`, `Place`, `Nullability`); the `ResolveCtx` interface; the codegen interfaces (`Codegen`, `OperationCodegen`, `ScopeCodegen`, `BodyCodegen`, `IncomingValues`); the `Receiver` / `ThisReceiver` / `CallableMethods` / `MethodCandidate` / `ResolvedMethod` types; the `LiteralCoercion` helper; and the `Weights` utility. The module SHALL depend only on JDK types plus the relocated `percolate-javapoet` module — the codegen interface surface's `CodeBlock` is `io.github.joke.percolate.javapoet.CodeBlock` (see `javapoet-relocation`). It SHALL NOT depend on `com.palantir.javapoet`, `percolate-annotations`, or `percolate-processor`.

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

The `percolate-spi` module SHALL provide the abstract `Container` base for declaring a container in one class, plus archetype convenience bases for the recurring shapes — `Conversion` (a unary `target ← input` conversion) and `Accessor` (a source-path-segment accessor) — all on the single uniform `ExpansionStrategy` surface. The `Container` base SHALL implement **both** `ExpansionStrategy` (its kind-local rules) and `SourceProjection` (projecting its kind to its own intermediate), so a container author still writes a single class. There SHALL be **no candidate-iterating mixin**, because the engine, not the strategy, sources inputs. A container declares its type predicate, element extractor, kind-local snippets, and its mapping over its own intermediate; the base emits the `Rule`s. The `Conversion` base wires each author-declared input into a rule with one `from` premise; the `Accessor` base reads the segment and parent type and wires the `Read`.

#### Scenario: No candidate-iterating mixin exists
- **WHEN** the `io.github.joke.percolate.spi` package is inspected
- **THEN** there is no `CombinatorialMatch` (or any mixin whose default `expand` iterates `demand.candidates()`)

#### Scenario: A container is authored on the uniform surface
- **WHEN** a developer declares a container
- **THEN** it extends `Container`, supplying `matches`/`element`, its kind-local snippets, and its functor-lift `map`, and it reads no candidates

#### Scenario: A conversion or accessor is authored on its archetype base
- **WHEN** a developer declares a unary conversion or a source accessor
- **THEN** it extends `Conversion` (supplying the input-typed conversion steps) or `Accessor` (supplying the member match for the segment), and the base wires the rule or the read — the author reads no candidates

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
nor any second model of the type system (a type use only carries the type of the compiler and its nullness), nor any reference to the engine's goal table,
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
an **opaque pass-through token**: it MAY hold one, store it in a `Rule`/`Premise`, and hand it back to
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

### Requirement: Weights.CONTAINER constant

The percolate-spi module SHALL expose a constant `CONTAINER` (a positive `int`) on `io.github.joke.percolate.spi.Weights` representing the base cost of a container-shaped hop. `Weights.CONTAINER` SHALL equal two steps, so it is heavier than `Weights.STEP` and `Weights.METHOD` and cheaper than `Weights.EXPENSIVE` (three steps). The container built-in strategies (`OptionalContainer`, `ListContainer`, `SetContainer`, `ArrayContainer` — extending the single `Container` base, with `CollectionContainer` as a shared collection base) SHALL use this constant as the base `weight` of the container rules they emit.

#### Scenario: Weights.CONTAINER exists and is positive
- **WHEN** the source of `Weights` is inspected
- **THEN** the class declares a public static final int `CONTAINER`
- **AND** `Weights.CONTAINER > 0`

#### Scenario: Weights.CONTAINER value
- **WHEN** `Weights.CONTAINER` is read
- **THEN** the value is `2000`

### Requirement: Source-facing SourceProjection SPI

The `percolate-spi` module SHALL ship a second author interface, `io.github.joke.percolate.spi.SourceProjection`, discovered the same way as `ExpansionStrategy` (`ServiceLoader`). A `SourceProjection` answers "what other types may this source be viewed as?". `ResolveCtx.viewsOf(source)` SHALL give the source and each projected type, and a strategy that maps elements SHALL read it. A projection SHALL return an empty stream for a source it does not recognise. The engine SHALL name no container kind.

#### Scenario: A collection source is projected to its element stream
- **WHEN** a `List<X>` source is viewed and a stream container's `SourceProjection` is registered
- **THEN** the views contain `Stream<X>`

#### Scenario: An unrecognised source projects nothing
- **WHEN** a `SourceProjection` is handed a source it does not recognise
- **THEN** it returns an empty stream

### Requirement: A type and its nullness are one value

The SPI SHALL have one immutable value for the use of a type. It SHALL contain the type of the compiler, its nullness, and the same value for each type argument, array component and bound of a wildcard. Goals, premises, rules and reads SHALL use this value. No part of the SPI SHALL give a type and its nullness as two values.

#### Scenario: The parts of a type
- **WHEN** a strategy examines the target `List<@Nullable String>` of a null-marked class
- **THEN** the value gives `NON_NULL` for the list and `NULLABLE` for its argument

#### Scenario: Two equal types
- **WHEN** two values have the same type and the same nullness in each part, but one has an annotation and the other one only the mark of its class
- **THEN** the two values are equal

## REMOVED Requirements

### Requirement: ExpansionStrategy has two questions and no priority
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A strategy answers for one goal" and "A strategy reads one step of a source path".

### Requirement: A strategy can ask for one argument
**Reason**: The strategy interface has new questions and answers.
**Migration**: The engine creates the goal for a default. A strategy uses the premise for the same source.

### Requirement: Directive type
**Reason**: The strategy interface has new questions and answers.
**Migration**: A goal gives the options of its binding.

### Requirement: OperationSpec carries consumed option keys
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A rule states the options that it used".

### Requirement: OperationSpec may request a deduplicated class member
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A rule can request a member of the generated class".

### Requirement: OperationSpec result type
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A rule states what it needs".

### Requirement: Demand decision context
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A strategy answers for one goal".

### Requirement: The produce demand shows its one declared source
**Reason**: The strategy interface has new questions and answers.
**Migration**: The source is a part of the goal.

### Requirement: TypeProbe and Containers forward to the ResolveCtx seam
**Reason**: The strategy interface has new questions and answers.
**Migration**: Use the methods of `ResolveCtx`.

### Requirement: Two strategy questions, both candidate-free and myopic
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A strategy answers for one goal".

### Requirement: Port declares an explicit sourcing mode
**Reason**: The strategy interface has new questions and answers.
**Migration**: The kind of a premise states it.

### Requirement: BodyCodegen complete-body codegen shape
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "BodyCodegen gives a complete method body".

### Requirement: Source-aware render context for BodyCodegen
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "The render context of a BodyCodegen".

### Requirement: Built-in strategies bind to ExpansionStrategy
**Reason**: Replaced by "Each built-in strategy binds to ExpansionStrategy", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: Nullness handling and source accessors are strategies
**Reason**: Replaced by "Defaults, null-safe mappings and accessors are strategies", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.
