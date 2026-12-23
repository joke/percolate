# Spec Delta

## ADDED Requirements

### Requirement: A sequence container uses the intermediate that its author declares

A sequence container SHALL emit an `iterate` Operation to its own intermediate type and a `collect` Operation from it, for its own kind only. JVM collections use `Stream<E>`, a reactive container uses its own reactive type. No intermediate SHALL be privileged. A presence wrapper, for example `Optional`, SHALL NOT emit `iterate` or `collect`.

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
- **WHEN** an `Optional<T>` feeds a `@Nullable T`, or a `T` with no declared nullness
- **THEN** the generated code is `opt.orElse(null)`

#### Scenario: Unwrap to a non-null target
- **WHEN** an `Optional<T>` feeds a non-null `T` and the binding has no default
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
- **THEN** the list contains `null` for each empty element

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
- **THEN** the generated code maps the elements without a guard and without a filter

## MODIFIED Requirements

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

## REMOVED Requirements

### Requirement: Containers iterate and collect through an author-declared intermediate
**Reason**: An `Optional` is presence and no longer opens a stream.
**Migration**: See "A sequence container uses the intermediate that its author declares". Write a conversion method for `Optional<T>` to a collection.

### Requirement: Wrap and unwrap are plain Operations
**Reason**: `unwrap` no longer throws.
**Migration**: See "Wrap and unwrap are total plain Operations". Declare a `defaultValue`, a `@Nullable` target, or a method with an `Optional` parameter.

### Requirement: Cross-kind and flatten emerge from Stream OR-matching
**Reason**: The flattening left out empty elements without an error.
**Migration**: See "Cross-kind and flatten conversions emerge from single-kind Operations". Write a conversion method that filters the list.

### Requirement: Element mapping honours the nullness of the target element
**Reason**: A list left out `null` results without an error.
**Migration**: See "Element mapping keeps each element". Declare `List<@Nullable B>`, or a method that returns a non-null result.
