# Spec Delta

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

## MODIFIED Requirements

### Requirement: A container projects its own kind to its intermediate for cross-kind grounding

A container SHALL implement `SourceProjection` (design D8) to project an in-scope source of **its own
kind**, or of a subtype of it, to its declared intermediate, with the nullness of the element — a JVM-collection container projects `Cont<X> → Stream<X>`; a
reactive container projects `Flux<X> → Flux<X>`. With this projection the stream strategy
maps the elements of a cross-kind source without the engine naming any kind:
the intermediate is then made by the `iterate` rule of the same container. A
container SHALL project **only** its own kind and SHALL NOT project across paradigms (no
`Flux → Stream`), so cross-paradigm bridges stay un-invented (see "No engine-invented cross-paradigm
bridges").

#### Scenario: A list projects to a stream so a stream map grounds across the kind boundary
- **WHEN** `Optional<Set<Claw>>` is demanded from a `List<Paw>` source (cross-kind, mismatched nesting)
- **THEN** the list container's projection contributes `Stream<Paw>`, and the decomposed
  `wrap ← collect ← map ← iterate` pipeline has concrete goals only

#### Scenario: A subtype of the container
- **WHEN** a `Set<B>` is demanded from an `ArrayList<@Nullable A>` source
- **THEN** the projection of the list container contributes `Stream<@Nullable A>`
