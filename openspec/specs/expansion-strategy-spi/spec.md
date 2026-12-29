# Expansion Strategy SPI Spec

## Purpose

This spec defines the strategy author surface for the expansion engine: immutable result types, strategy interfaces, built-in strategies, and service registration via ServiceLoader and AutoService.

## Requirements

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

### Requirement: ResolveCtx is the narrow type-query seam

The percolate-spi module SHALL define `io.github.joke.percolate.spi.ResolveCtx` as a single narrow,
mockable **type-query seam**: beyond `callableMethods()` and the generic `option(String)` lookup, it exposes the
purpose-built type and member-reflection questions the engine and strategies actually ask — realised as ~35
methods, not the originally-measured ~13, once type-algebra (`isSameType`/`isAssignable`/`erasure`/`isPrimitive`/
`isArray`/`isDeclared`/`typeArgument`/`declaredType`/`arrayType`/`boxed`/
`unboxed`/`simpleName`/`qualifiedName`/…), higher-level container/type predicates (`isList`/`isSet`/
`isOptional`/`isStream`/`isCollection`/`isEnum`/`isReferenceType`/`isType`/`typeElementNamed`),
and the two queries for members (`members`/`everyMember`, see `member-access`) are all counted. A strategy SHALL read
the constructors, methods, fields and enum constants of a class only through these queries: each `Member` has the types
of its use, the type variables that it declares itself, and the declaration that it holds serves only for the position of an
error. It SHALL NOT expose `typeSpace()`, `mapperType()`, or `currentMethod()`,
nor any second model of the type system (a type use only carries the type of the compiler and its nullness), nor any reference to the engine's goal table,
`MapperStep`, or any other type from `processor.internal.graph` or `processor.internal.stages.*`. It SHALL NOT expose a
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
- **WHEN** a strategy calls `ctx.isSameType(a, b)` or `ctx.typeArgument(t, 0)`
- **THEN** the seam returns the answer (a `boolean` or another opaque token) without the caller
  needing to call `types()`/`elements()` itself

#### Scenario: A member of a generic class
- **WHEN** a strategy calls `ctx.members` for a `Box<String>` that declares `T getValue()`
- **THEN** the member has the type `String`

#### Scenario: types()/elements() remain only as the production-impl delegation seam
- **WHEN** the `ResolveCtx` interface is inspected
- **THEN** it still declares `types()` and `elements()`, and it declares no `typeSpace()`, `mapperType()`,
  or `currentMethod()` method, and no method returning a `processor.internal.graph` or `processor.internal.stages.*` type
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
- **WHEN** a strategy calls `ctx.option("percolate.time.zone")` and the option is set to `UTC`
- **THEN** the seam returns `Optional.of("UTC")`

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

The SPI SHALL have one immutable value for the use of a type. It SHALL contain the type of the compiler, its nullness, and the same value for each type argument, array component and bound of a wildcard. Goals, premises, rules and reads SHALL use this value. No part of the SPI SHALL give a type and its nullness as two values.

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

### Requirement: A strategy answers for one goal

`ExpansionStrategy` SHALL have two questions: which rules solve a goal, and which values one segment of a source path gives. Both SHALL be empty by default. A strategy SHALL decide only from its question and the type seam. It SHALL NOT see other goals, other strategies or the graph.

#### Scenario: A conversion
- **WHEN** a strategy converts a `String` to a `UUID`
- **THEN** it answers a goal with the target `UUID` and names `String` as the type that it needs

#### Scenario: An element type
- **WHEN** a strategy maps the elements of its own container type
- **THEN** it reads the element type from the source of the goal and writes no type variable

### Requirement: A rule states what it needs

A rule SHALL have a label, a weight, its code and its premises. A premise SHALL be one of: the same source as a different type, the source as it is, a function for each element, a function for a present value, an ambient value, a parameter of the mapper method by its name, a declared child of the target, the source as one of its subtypes, or the declared target for a source without a branch. A rule SHALL be able to state that it can throw for a valid value.

#### Scenario: A function for each element
- **WHEN** a rule needs a function from `A` to `B` for each element
- **THEN** its code gets a complete lambda or the body for one element

#### Scenario: A rule that can throw
- **WHEN** one rule can throw and a different rule of the goal cannot
- **THEN** the rule that cannot throw is selected, also with a higher weight

#### Scenario: A premise for a source without a branch
- **WHEN** a rule needs the declared target for a source without a branch, and the author declared none
- **THEN** the rule is refused with the reason that the strategy gives

#### Scenario: A parameter by its name
- **WHEN** a rule needs the parameter `settings` as a type `S`, and the mapper method has `settings` with a different type
- **THEN** percolate converts the parameter, and the strategy does not see the parameters of the mapper method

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

### Requirement: A rule states its kind

A rule SHALL state what it does with the value: use, copy, call, map a present value, map each element, wrap, convert, build, or select by the subtype. The engine SHALL order the kinds. A strategy SHALL NOT be able to change this order with a weight.

#### Scenario: A cheap rule of a later case
- **WHEN** a strategy offers to wrap a sequence with the weight 0, and the sequence can be mapped by element
- **THEN** the elements are mapped

### Requirement: A weight counts the steps of a conversion

A weight SHALL compare only conversions of plain values and accessors. `Weights.STEP` SHALL be one step. A strategy MAY add `Weights.TIE_BREAK` to the worse one of two equal conversions.

#### Scenario: Two direct conversions
- **WHEN** two strategies convert `Instant` to `String` in one step, and one of them adds the tie-break
- **THEN** the other one is selected without an ambiguity

### Requirement: A strategy states the form of a type

An `ExpansionStrategy` SHALL be able to answer how a type is built with a `Shape`: the order of its form, its properties with their names, types, whether each is required and whether a complete mapping demands it, and the rule for the properties that are supplied. A shape SHALL NOT depend on the declarations of a mapper. A `Goal` SHALL NOT tell a strategy which parts of the target an author declared.

A strategy that reads segments of a source path SHALL be able to list the segments of a type, for the text of an error.

#### Scenario: A form of a third party
- **WHEN** a strategy of a third party gives a shape with an order below that of each built-in form
- **THEN** its form builds the type, without a change of the processor

#### Scenario: Two forms of the same order
- **WHEN** two strategies give a shape of the same lowest order for one type
- **THEN** the compilation fails, and the error names both strategies

### Requirement: An exception of a strategy names the strategy

If a strategy throws, the processor SHALL report a compile error with the class of the strategy, the method of the mapper and the message of the exception. This includes each `Error`, apart from a `VirtualMachineError` that is not a `StackOverflowError`.

#### Scenario: A null pointer in a strategy
- **WHEN** a third-party strategy throws a `NullPointerException` for a goal
- **THEN** the error names the class of the strategy and the method of the mapper

### Requirement: A strategy declares its options

A strategy SHALL be able to declare each compiler option that it reads, with the values that the option takes. A declared option SHALL be a supported option of the processor, and a value that it does not take SHALL be an error of the compilation.

#### Scenario: A declared option
- **WHEN** a strategy declares `money.scale`
- **THEN** it can read the value through the type seam

#### Scenario: A value that a declared option does not take
- **WHEN** a strategy declares `money.scale` with the values `2` and `4`, and the compiler gets `-Amoney.scale=3`
- **THEN** there is one error that names the option, the value and the values that it takes

### Requirement: A goal names its declared branches

A goal SHALL tell a strategy which branches the author declared for it, apart from its options. A rule SHALL state each branch that it uses. A branch that no rule of the plan states SHALL be reported as a declaration without an effect. The engine SHALL NOT read the content of a branch.

#### Scenario: A goal with a named method
- **WHEN** the return value of a method has a named method and branches
- **THEN** its goal has the branches, and has no options

#### Scenario: No strategy reads branches
- **WHEN** no strategy on the processor path answers a goal with branches
- **THEN** the compilation fails, and does not ignore the branches

### Requirement: The seam answers which subtypes a sealed type permits

`ResolveCtx` SHALL answer which subtypes a type permits. The answer SHALL be empty for a type that is not sealed, and for a compiler that does not know sealed types. The artifacts SHALL stay usable with a JDK 11.

#### Scenario: A sealed interface
- **WHEN** a strategy asks for a sealed interface that is compiled with Java 17 or later
- **THEN** it gets each permitted subtype in the order of the declaration

#### Scenario: A sealed type without a permits clause
- **WHEN** the subtypes of a sealed interface stand in the same file, and the interface has no `permits`
- **THEN** the strategy gets the same answer

#### Scenario: A JDK without sealed types
- **WHEN** the processor runs with a JDK 11
- **THEN** the answer is empty, and there is no error

### Requirement: A rule can render branches

The codegen surface SHALL have a form for a rule with branches. Its code SHALL get the source, the source level, and for each branch and for the "otherwise" the local variables and the value apart, so that it can end a body with `return` or with `yield`. The engine SHALL render the bodies, and SHALL NOT select the form.

#### Scenario: A body with a local variable
- **WHEN** a branch needs a local variable, and the code of the rule is a `switch` expression
- **THEN** the branch is a block that ends with `yield`

#### Scenario: A branch without a local variable
- **WHEN** a branch is one expression
- **THEN** the code of the rule can use it without a block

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

### Requirement: A strategy can offer a conversion as the last resort

The SPI SHALL have a weight for a conversion that is used only if no route through methods of the author exists. It SHALL be higher than the weight of each usual chain. The built-in conversions of texts, and of numbers to `BigInteger` and `BigDecimal`, SHALL use it.

#### Scenario: A chain of methods
- **WHEN** a chain of three methods and one unboxing gives the target, and a strategy offers one conversion as the last resort
- **THEN** the chain is selected

### Requirement: The use of a type says if it can be changed

The value for the use of a type SHALL say for the type and for each part of it if it is modifiable, unmodifiable or an unmodifiable view. The equality of two uses SHALL ignore this. A strategy SHALL NOT read an annotation to find it.

#### Scenario: A marked type
- **WHEN** a strategy examines the target `@Unmodifiable List<A>`
- **THEN** the value says that the list is unmodifiable

#### Scenario: Equality
- **WHEN** two uses differ only in a mark
- **THEN** they are equal, and one fits the other

#### Scenario: A supertype
- **WHEN** a strategy asks for a marked `ArrayList<A>` as a `List`
- **THEN** the result has the same mark

### Requirement: A goal says that its arguments are named

A goal with a named method SHALL say if the method gets the parameters of the mapper method by name, because the author declared no source. The answer SHALL be no by default.

#### Scenario: No source
- **WHEN** the author declares `using` without a `source`
- **THEN** the goal has the name of the method and no source, and says that the arguments are named

#### Scenario: A source with a default
- **WHEN** the author declares `using`, a `source` and a `defaultValue`
- **THEN** the goal does not say that the arguments are named
