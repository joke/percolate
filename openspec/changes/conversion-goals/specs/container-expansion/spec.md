# Spec Delta

## ADDED Requirements

### Requirement: Cross-kind and flatten conversions emerge from single-kind rules

Percolate SHALL produce cross-kind conversions (`List` to `Set`) and flatten conversions (`List<List<A>>` to `List<B>`) from single-kind rules over a shared intermediate, with no dedicated rule. No container and no engine component SHALL contain logic for more than one kind. A conversion SHALL NOT leave out an element.

#### Scenario: Mismatched nesting composes from single-kind rules
- **WHEN** `List<List<A>>` to `Optional<Set<B>>` is the goal with the outer `List` as the only source
- **THEN** each rule of the plan is single-kind or kind-free, and the result contains each element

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

### Requirement: Wrap and unwrap are total rules without a lambda

Wrapping and unwrapping SHALL be total rules with one premise and no scoped premise. `unwrap` of an `Optional` SHALL render `orElse(null)` and SHALL have a `NULLABLE` result. The generated code SHALL NOT contain `orElseThrow`.

#### Scenario: Wrap has no lambda
- **WHEN** `T` to `Optional<T>` is produced by wrapping
- **THEN** the rule has no scoped premise and is total

#### Scenario: Unwrap to a nullable or unmarked target
- **WHEN** an `Optional<T>` feeds a `@Nullable T`, or a `T` without null marking and `percolate.nullness.default` is `nullable`
- **THEN** an empty `Optional` gives `null`

#### Scenario: Unwrap to a non-null target
- **WHEN** an `Optional<T>` feeds a non-null `T`, or a `T` without null marking and `percolate.nullness.default` is not set, and the binding has no default
- **THEN** the compilation fails

### Requirement: A container projects its own kind to its intermediate

A container SHALL implement `SourceProjection` to project a source of **its own
kind**, or of a subtype of it, to its declared intermediate, with the nullness of the element — a JVM-collection container projects `Cont<X> → Stream<X>`; a
reactive container projects `Flux<X> → Flux<X>`. With this projection the stream strategy
maps the elements of a cross-kind source without the engine naming any kind:
the intermediate is then made by the `iterate` rule of the same container. A
container SHALL project **only** its own kind and SHALL NOT project across paradigms (no
`Flux → Stream`), so cross-paradigm bridges stay un-invented (see "No engine-invented cross-paradigm
bridges").

#### Scenario: A list projects to a stream so a stream map crosses the kind boundary
- **WHEN** `Optional<Set<Claw>>` is the goal for a `List<Paw>` source (cross-kind, mismatched nesting)
- **THEN** the list container's projection contributes `Stream<Paw>`, and the decomposed
  `wrap ← collect ← map ← iterate` pipeline has concrete goals only

#### Scenario: A subtype of the container
- **WHEN** a `Set<B>` is the goal for an `ArrayList<@Nullable A>` source
- **THEN** the projection of the list container contributes `Stream<@Nullable A>`

## MODIFIED Requirements

### Requirement: A sequence container uses the intermediate that its author declares

A sequence container SHALL give an `iterate` rule to its own intermediate type and a `collect` rule from it, for its own kind only. JVM collections use `Stream<E>`, a reactive container uses its own reactive type. No intermediate SHALL be privileged. A presence wrapper SHALL NOT emit `collect`. An `Optional` SHALL also not emit `iterate`, because an empty `Optional` in a list would disappear without an error. A `Mono` SHALL emit `iterate`, because an empty `Mono` in a `Flux` is the usual behaviour of a reactive stream.

#### Scenario: A list iterates and a set collects through Stream
- **WHEN** a `Stream<E>` is the goal for a `List<E>` source, and a `Set<E>` from a `Stream<E>` source
- **THEN** the `List` container gives `iterate` and the `Set` container gives `collect`, each without knowledge of the other kind

#### Scenario: A reactive container uses its own intermediate
- **WHEN** a third-party `Flux` container is declared
- **THEN** it iterates and collects through its own reactive intermediate, with no engine change

#### Scenario: An Optional is not a sequence
- **WHEN** a `List<T>` is the goal for an `Optional<T>` source and no conversion method exists
- **THEN** the compilation fails

### Requirement: No engine-invented cross-paradigm bridges

The engine SHALL NOT synthesise a conversion between container paradigms that no strategy declared. A
collection ↔ reactive bridge (e.g. a blocking `Flux → List` via `collectList().block()`) is produced
only if a strategy explicitly emits it; absent that, the goal is reported as without a solution. This keeps
reactive code from being silently given a blocking conversion.

#### Scenario: Reactive-to-collection is not auto-bridged
- **WHEN** a `List<B>` target has only a `Flux<A>` source and no strategy declares the bridge
- **THEN** no blocking conversion is generated and the goal has no solution

### Requirement: Wrappers map presence in their own kind

A presence wrapper SHALL give a same-kind `mapPresence` rule with a scoped premise
(`Optional<A> → Optional<B>`, child `A → B`) that preserves presence, distinct from the stream path
(a wrapper has no `collect` terminal). `Optional<A> → Optional<B>` SHALL render `opt.map(a -> …)`, not
a stream round-trip.

#### Scenario: Optional maps presence directly
- **WHEN** `Optional<A> → Optional<B>` is produced
- **THEN** the plan contains a `mapPresence` rule rendering `opt.map(a -> …)`, with
  no `iterate`/`collect`

## REMOVED Requirements

### Requirement: Containers helper
**Reason**: No module uses it.
**Migration**: Use the methods of `ResolveCtx`.

### Requirement: Element mapping is a functor lift grounded by matching
**Reason**: There are no type variables.
**Migration**: A container states a function for each element, see `expansion-strategy-spi`.

### Requirement: Scope-ownership invariant for containers
**Reason**: There are no scopes.
**Migration**: None.

### Requirement: Cross-kind and flatten conversions emerge from single-kind Operations
**Reason**: Replaced by "Cross-kind and flatten conversions emerge from single-kind rules", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: Wrap and unwrap are total plain Operations
**Reason**: Replaced by "Wrap and unwrap are total rules without a lambda", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: A container projects its own kind to its intermediate for cross-kind grounding
**Reason**: Replaced by "A container projects its own kind to its intermediate", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.
