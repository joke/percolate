# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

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

## REMOVED Requirements

### Requirement: The produce demand gives the nullness of an element type

**Reason**: The nullness of an element is a part of the demanded type. The answer depended on the mark of the mapper instead of the mark of the class that declares the target.
**Migration**: Read the nullness of the first type argument of the demanded type use.
