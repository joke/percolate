# Container Expansion Spec

## Purpose

This spec defines container expansion: the `Containers` type-shape helper and the one-class-per-container strategies (`Optional` / `List` / `Set` / `Array`) that compose container conversions through each container's **own author-declared intermediate** (JDK containers over `Stream<E>`; a reactive container over its own type — no privileged universal intermediate). Each container emits plain kind-local `iterate` / `collect` / `wrap` / `unwrap` Operations for its own kind only, plus a same-kind functor-lift `mapPresence`; an `Optional` is presence and emits no `iterate`, so no conversion leaves out an empty element; a generic, kind-free stream strategy emits the scope-owning `map` / `flatMap` over `Stream` Values. Element mapping is a functor lift grounded by type-variable matching (see `polymorphic-conversion`); cross-kind and flatten conversions emerge from composing over shared intermediates — bootstrapped by each container's `SourceProjection` of its own kind to its intermediate, no Operation knowing two kinds — under the scope-ownership invariant (only an element edge crosses a child-scope boundary). The engine invents no cross-paradigm bridge.

## Requirements

### Requirement: Containers helper

The percolate-spi module SHALL ship a public utility class
`io.github.joke.percolate.spi.Containers` exposing static
type-shape predicates and accessors for use by container
strategies — both built-in and external. The class SHALL be `final`
with a private constructor (no instances). It SHALL reside in the
`percolate-spi` Gradle module so that third-party strategy authors
can use it without depending on the processor module.

The class SHALL expose at least these methods:

- `boolean isOptional(TypeMirror t, ResolveCtx ctx)` — true iff `t`
  is a declared type whose erasure is `java.util.Optional`.
- `boolean isStream(TypeMirror t, ResolveCtx ctx)` — true iff `t` is
  a declared type whose erasure is `java.util.stream.Stream`.
- `boolean isReferenceType(TypeMirror element)` — true iff `element`
  is a reference type (declared, array, or type variable), i.e. usable
  as a generic type argument; false for a primitive.
- `boolean isList(TypeMirror t, ResolveCtx ctx)` — true iff `t` is a
  declared type whose erasure is `java.util.List`.
- `boolean isSet(TypeMirror t, ResolveCtx ctx)` — true iff `t` is a
  declared type whose erasure is `java.util.Set`.
- `boolean isCollection(TypeMirror t, ResolveCtx ctx)` — true iff
  `t` is a declared type assignable to `java.util.Collection`, i.e.
  a `Collection` or a subtype thereof.
- `boolean isIterable(TypeMirror t, ResolveCtx ctx)` — true iff `t`
  is a declared type whose erasure is `java.lang.Iterable`, or a
  subtype thereof.
- `boolean isArray(TypeMirror t)` — true iff `t` is an array type.
- `TypeMirror typeArgument(TypeMirror declaredType, int index)` —
  returns the `index`-th type argument of a parameterised declared
  type. Behaviour for raw types or out-of-range indices is
  unspecified by the helper (callers SHALL `is*`-check first).
- `TypeMirror arrayComponentType(TypeMirror arrayType)` — returns
  the component type of an array.

The helper SHALL NOT throw on a non-applicable input to the
`is*` predicates — these SHALL return `false` and not throw. The
accessor methods (`typeArgument`, `arrayComponentType`) MAY throw if
the caller violates the precondition (e.g., calling
`arrayComponentType` on a non-array type).

#### Scenario: isOptional matches parameterised and raw Optional
- **WHEN** `Containers.isOptional(<Optional<String>>, ctx)` is invoked
- **THEN** returns `true`
- **WHEN** `Containers.isOptional(<Optional>, ctx)` (raw) is invoked
- **THEN** returns `true`
- **WHEN** `Containers.isOptional(<String>, ctx)` is invoked
- **THEN** returns `false`

#### Scenario: isList matches only the List erasure
- **WHEN** `Containers.isList(<List<String>>, ctx)` is invoked
- **THEN** returns `true`
- **WHEN** `Containers.isList(<ArrayList<String>>, ctx)` is invoked
- **THEN** returns `false` (only the exact erasure matches; ArrayList is a List but not List itself)

#### Scenario: isIterable matches the broad subtype family
- **WHEN** `Containers.isIterable(<List<String>>, ctx)` is invoked
- **THEN** returns `true`
- **WHEN** `Containers.isIterable(<Collection<String>>, ctx)` is invoked
- **THEN** returns `true`
- **WHEN** `Containers.isIterable(<String[]>, ctx)` is invoked
- **THEN** returns `false` (arrays do not implement `Iterable`)

#### Scenario: typeArgument extracts the element type
- **WHEN** `Containers.typeArgument(<List<Dog>>, 0)` is invoked
- **THEN** returns the `TypeMirror` for `Dog`

#### Scenario: arrayComponentType extracts the element type
- **WHEN** `Containers.arrayComponentType(<Dog[]>)` is invoked
- **THEN** returns the `TypeMirror` for `Dog`

### Requirement: A container projects its own kind to its intermediate for cross-kind grounding

A container SHALL implement `SourceProjection` (design D8) to project an in-scope source of **its own
kind** to its declared intermediate — a JVM-collection container projects `Cont<X> → Stream<X>`; a
reactive container projects `Flux<X> → Flux<X>`. This source-facing projection is what lets the engine
ground a type-variable element-map port against a cross-kind source without the engine naming any kind:
the projected intermediate is then produced target-driven by the same container's `iterate`. A
container SHALL project **only** its own kind and SHALL NOT project across paradigms (no
`Flux → Stream`), so cross-paradigm bridges stay un-invented (see "No engine-invented cross-paradigm
bridges").

#### Scenario: A list projects to a stream so a stream map grounds across the kind boundary
- **WHEN** `Optional<Set<Claw>>` is demanded from a `List<Paw>` source (cross-kind, mismatched nesting)
- **THEN** the list container's projection contributes `Stream<Paw>`, and the decomposed
  `wrap ← collect ← map ← iterate` pipeline grounds with every demand concrete

### Requirement: Element mapping is a functor lift grounded by matching

The per-element transform SHALL be a generic functor lift declared per container: *given child
`A → B`, produce `F<B> ← F<A>`*, emitted as a scope-owning `OperationSpec` whose input port is `F<A>`
for a type variable `A` and whose child scope is `A → B`. The engine grounds `A` by **matching** the
`F<A>` port against an in-scope concrete source (see `polymorphic-conversion` / `graph-expansion`), not
by the strategy reading candidates and not by demanding an abstract type. The child scope then expands
on the same work-list confined to the child scope.

#### Scenario: The map input element type is grounded from the source
- **WHEN** a `Stream<B>` is demanded and a `Stream<A> → Stream<B>` lift is offered with a
  `Stream<Person>` source in scope
- **THEN** the engine grounds `A := Person`, the child scope becomes `Person → B`, and `B` resolves on
  the work-list like a method return-root

#### Scenario: The lift names no specific container kind in its grounding
- **WHEN** the functor-lift strategy and its grounding are inspected
- **THEN** the lift declares `F<B> ← F<A>` for its own `F` and the grounding mechanic references no
  container kind by name

#### Scenario: Nested containers nest scopes
- **WHEN** the target is `List<List<B>>` from `List<List<A>>`
- **THEN** the chosen lift's child plan contains another scope-owning lift Operation

### Requirement: Wrappers map presence in their own kind

A presence wrapper SHALL emit a same-kind scope-owning `mapPresence` Operation
(`Optional<A> → Optional<B>`, child `A → B`) that preserves presence, distinct from the stream path
(a wrapper has no `collect` terminal). `Optional<A> → Optional<B>` SHALL render `opt.map(a -> …)`, not
a stream round-trip.

#### Scenario: Optional maps presence directly
- **WHEN** `Optional<A> → Optional<B>` is produced
- **THEN** the plan contains a scope-owning `mapPresence` Operation rendering `opt.map(a -> …)`, with
  no `iterate`/`collect`

### Requirement: No engine-invented cross-paradigm bridges

The engine SHALL NOT synthesise a conversion between container paradigms that no strategy declared. A
collection ↔ reactive bridge (e.g. a blocking `Flux → List` via `collectList().block()`) is produced
only if a strategy explicitly emits it; absent that, the demand is reported unrealisable. This keeps
reactive code from being silently given a blocking conversion.

#### Scenario: Reactive-to-collection is not auto-bridged
- **WHEN** a `List<B>` target is fed only by a `Flux<A>` source and no strategy declares the bridge
- **THEN** no blocking conversion is generated and the demand has no producer

### Requirement: Scope-ownership invariant for containers

Only an element edge SHALL cross a container child-scope boundary, from the result for each element to the
container Operation (see `graph-model` "Scope tree and child-scope ownership"). This replaces the former
strictly-linear REALISED-chain invariant.

#### Scenario: Element values stay inside the child scope
- **WHEN** the child plan for an element mapping is extracted
- **THEN** every vertex it contains belongs to the child scope, and the parent plan references it
  only through the element edge

### Requirement: A sequence container uses the intermediate that its author declares

A sequence container SHALL emit an `iterate` Operation to its own intermediate type and a `collect` Operation from it, for its own kind only. JVM collections use `Stream<E>`, a reactive container uses its own reactive type. No intermediate SHALL be privileged. A presence wrapper SHALL NOT emit `collect`. An `Optional` SHALL also not emit `iterate`, because an empty `Optional` in a list would disappear without an error. A `Mono` SHALL emit `iterate`, because an empty `Mono` in a `Flux` is the usual behaviour of a reactive stream.

#### Scenario: A list iterates and a set collects through Stream
- **WHEN** a `Stream<E>` is demanded from a `List<E>` source, and a `Set<E>` from a `Stream<E>` source
- **THEN** the `List` container emits `iterate` and the `Set` container emits `collect`, each without knowledge of the other kind

#### Scenario: A reactive container uses its own intermediate
- **WHEN** a third-party `Flux` container is declared
- **THEN** it iterates and collects through its own reactive intermediate, with no engine change

#### Scenario: An Optional is not a sequence
- **WHEN** a `List<T>` is demanded from an `Optional<T>` source and no conversion method exists
- **THEN** the compilation fails

### Requirement: Wrap and unwrap are total plain Operations

Wrapping and unwrapping SHALL be plain, unary, total Operations without a child scope. `unwrap` of an `Optional` SHALL render `orElse(null)` and SHALL have a `NULLABLE` result. The generated code SHALL NOT contain `orElseThrow`.

#### Scenario: Wrap emits no child scope
- **WHEN** `T` to `Optional<T>` is produced by wrapping
- **THEN** the emitted Operation declares no child scope and is total

#### Scenario: Unwrap to a nullable or unmarked target
- **WHEN** an `Optional<T>` feeds a `@Nullable T`, or a `T` without null marking and `percolate.nullness.default` is `nullable`
- **THEN** an empty `Optional` gives `null`

#### Scenario: Unwrap to a non-null target
- **WHEN** an `Optional<T>` feeds a non-null `T`, or a `T` without null marking and `percolate.nullness.default` is not set, and the binding has no default
- **THEN** the compilation fails

### Requirement: Cross-kind and flatten conversions emerge from single-kind Operations

Percolate SHALL produce cross-kind conversions (`List` to `Set`) and flatten conversions (`List<List<A>>` to `List<B>`) from single-kind Operations over a shared intermediate, with no dedicated Operation. No container and no engine component SHALL contain logic for more than one kind. A conversion SHALL NOT leave out an element.

#### Scenario: Mismatched nesting composes from single-kind Operations
- **WHEN** `List<List<A>>` to `Optional<Set<B>>` is demanded with the outer `List` as the only source
- **THEN** each Operation of the plan is single-kind or kind-free, and the result contains each element

#### Scenario: A list of Optional values is not flattened
- **WHEN** a `List<Optional<A>>` feeds a `List<A>` with non-null elements
- **THEN** the compilation fails, because an empty element would disappear without an error

#### Scenario: A list of Optional values without null marking
- **WHEN** a `List<Optional<A>>` feeds a `List<A>` and nothing marks the mapper
- **THEN** the compilation fails if `percolate.nullness.default` is not set
- **AND** the list contains `null` for each empty element if the option is `nullable`

#### Scenario: An Optional feeds an empty reactive value
- **WHEN** an `Optional<A>` feeds a `Mono<B>` and a conversion from `A` to `B` exists
- **THEN** an empty `Optional` gives an empty `Mono`, and the generated code never gives a `null` `Mono`

### Requirement: Element mapping keeps each element

An element mapping into a collection SHALL demand the target element with its declared nullness. A `null` result SHALL stay in a collection that permits `null` elements. A `NULLABLE` result for a non-null element SHALL be a compile error.

#### Scenario: The target permits null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of `List<@Nullable B>`
- **THEN** the list contains `null` for each `null` result

#### Scenario: The target has non-null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `List<B>`
- **THEN** the compilation fails

#### Scenario: A Flux of non-null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `Flux<B>` and the stream strategies are present
- **THEN** the compilation fails

#### Scenario: A mapper method that is a container mapping
- **WHEN** `List<@Nullable B> map(List<A>)` uses a `@Nullable` conversion from `A` to `B`
- **THEN** the generated code calls the conversion and does not call `map`

#### Scenario: The mapper has no null marking
- **WHEN** a `@Nullable` conversion result feeds the elements of `List<B>` and nothing marks the mapper
- **THEN** the compilation fails if `percolate.nullness.default` is not set
- **AND** the list contains `null` for each `null` result if the option is `nullable`

### Requirement: Presence mapping accepts a null result where the wrapper does

A presence mapping SHALL demand its target element as `NULLABLE` when the wrapper changes `null` to an empty value. In all other cases it SHALL demand a `NON_NULL` element.

#### Scenario: Optional becomes empty
- **WHEN** a `@Nullable` conversion result feeds the element of `Optional<B>` from `Optional<A>`
- **THEN** the generated code is `opt.map(a -> …)` without a guard, and a `null` result gives an empty `Optional`

#### Scenario: A single reactive value rejects null
- **WHEN** a presence mapping of `Mono<A>` to `Mono<B>` demands its target element
- **THEN** the element is demanded as `NON_NULL`

### Requirement: One value becomes a stream in one step

A strategy SHALL offer `Stream.of(x)` for a value that fits a `NON_NULL` element, if the demand is a `Stream` of the type of the value. It SHALL offer `Stream.ofNullable(x)` for a value that can be `null` only if the declared source of the demand is `NULLABLE`. For an array it SHALL offer `Stream.ofNullable(x)` instead of `Stream.of(x)`, which makes a stream of the elements. A different value SHALL NOT disappear from a stream. It SHALL weigh less than each route through a `List`, a `Set` or an `Optional`.

#### Scenario: A value that is never null
- **WHEN** a `NON_NULL` `String` source feeds a `Stream<String>` slot
- **THEN** the generated code is `Stream.of(s)`

#### Scenario: A value that can be null
- **WHEN** a `@Nullable String` source feeds a `Stream<String>` slot
- **THEN** the generated code is `Stream.ofNullable(s)`, and no `null` check that throws is generated

#### Scenario: A conversion with a nullable result
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `List<B>`, and the source is a `List<A>`
- **THEN** the compilation fails, and no `Stream.ofNullable` leaves out an element

### Requirement: A conversion of an element stays in the container of the source

If a conversion can run in the container of the source or after the change to a stream, with the same number of steps, it SHALL run in the container of the source. If `map` and `flatMap` need the same number of steps, `map` SHALL win, so that the structure of the source stays.

#### Scenario: A conversion runs inside an Optional
- **WHEN** an `Optional<UUID>` source feeds a `@Nullable String` slot, and a conversion from `UUID` to `String` exists
- **THEN** the generated code converts with `Optional.map` before it calls `orElse(null)`

#### Scenario: Nested containers keep their structure
- **WHEN** a `List<List<UUID>>` source feeds a `List<List<String>>` slot
- **THEN** the generated code contains no `flatMap`
