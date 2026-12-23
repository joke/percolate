# Spec Delta

## ADDED Requirements

### Requirement: Equal costs are an ambiguity

If two different producers of a `Value` in the selected plan have the same lowest cost, extraction SHALL report an ambiguity for that `Value`. It SHALL NOT select by identity, by name, by registration order or by creation order. An equal cost outside the selected plan SHALL have no effect.

#### Scenario: Two conversion methods are equal
- **WHEN** a mapper has `String a(UUID id)` and `String b(UUID id)`, and a `UUID` source feeds a `String` slot
- **THEN** the compilation fails

#### Scenario: The order of the declarations has no effect
- **WHEN** the two methods are declared in the opposite order
- **THEN** the compilation fails with an error that names the same two methods

#### Scenario: An equal cost on a rejected route
- **WHEN** two producers of an intermediate value have equal costs and a cheaper route does not use that value
- **THEN** no ambiguity is reported

#### Scenario: The selection is repeatable
- **WHEN** the same sources are compiled more than once
- **THEN** each compilation gives the same plan or the same error

#### Scenario: A producer that needs the value itself
- **WHEN** two values can produce each other without a cost, and only one of them has a different producer
- **THEN** no ambiguity is reported

### Requirement: The cheapest plan does not depend on the reading order

Extraction SHALL find the cheapest plan for each graph, also if values can produce each other. The order in which it reads values, ports and producers SHALL NOT have an effect on a cost or on reachability.

#### Scenario: Two values can produce each other
- **WHEN** `A` has a producer from a leaf with the weight 10 and a producer from `B` with the weight 1, `B` has one producer from `A` with the weight 1, and one Operation without a weight needs both
- **THEN** `A` costs 10, `B` costs 11 and the Operation costs 21, in each order of its ports

#### Scenario: No producer outside the cycle
- **WHEN** two values can produce each other and neither has a different producer
- **THEN** both are unreachable

### Requirement: Cost is a vector of three ordered components

Selection SHALL compare one `Cost` value. Its components SHALL be, in this order: **totality** (fewer partial Operations win), **weight** (the lower sum wins), and **origin** (the lower sum wins). At an Operation the components add. At a `Value` the minimum wins. An additional Operation SHALL NOT make a plan cheaper in any component. A new preference SHALL be a new component.

#### Scenario: Totality wins over weight
- **WHEN** two producers differ in totality
- **THEN** the producer with fewer partial Operations wins, independent of weight

#### Scenario: Weight wins over origin
- **WHEN** a method of the mapper itself needs one more conversion step than a method of a used type
- **THEN** the method of the used type wins

#### Scenario: An Operation without a weight
- **WHEN** an Operation with the weight 0 is added to a plan
- **THEN** the cost of the plan stays equal or increases

#### Scenario: A declared option does not cause a detour
- **WHEN** a binding declares a `zone`, its source and target have the same type, and a longer route could use the zone
- **THEN** the plan assigns the value directly, and the processor reports that the `zone` has no effect

### Requirement: Origin prefers the mapper itself, then the order of uses

The origin of a call SHALL be 0 for a method of the mapper itself and the one-based position in `uses` for a method of a used type. The origin of each other Operation SHALL be 0. No strategy SHALL supply or read the origin.

#### Scenario: A strategy does not know the origin
- **WHEN** the offers of the conversion-method strategy for an own method and for a used method are compared
- **THEN** they have the same weight and no other statement of preference

## MODIFIED Requirements

### Requirement: Reachability is derived from cost

There SHALL be no stored satisfaction predicate on the graph; a vertex is reachable **iff** its
extraction `Cost` is finite (`< Cost.INFINITE`). `ExtractedPlan` SHALL expose `reachable(Value)` (and
the underlying `cost(Value)`), computed by the same extraction, so a cycle without a derivation from a
supply root yields `Cost.INFINITE` and is never chosen. Downstream consumers (realisation
diagnostics, the full debug dump) SHALL query this rather than a SAT bit.

#### Scenario: Reachable iff finite cost
- **WHEN** a `Value`'s only producers form a zero-weight cycle with no acyclic derivation from a
  supply root
- **THEN** `reachable` for that Value is false because its cost is `Cost.INFINITE`

#### Scenario: No stored SAT predicate
- **WHEN** the graph and plan surfaces are inspected
- **THEN** reachability is available only as a derived query over extraction cost, with no
  `markSat`/`isSat` predicate stored on the graph

### Requirement: Total producers dominate partial producers

Totality SHALL be the **most significant component** of the `Cost` vector: a producer whose subtree
contains fewer **partial** Operations (a production that may throw on a structurally-valid input —
`unwrap`/`orElseThrow`, `[requireNonNull]`, counted transitively through ports and child plans) is
strictly preferred, **independent of weight**, because the single `min`-over-`Cost` comparison orders
the totality component ahead of the weight component. A partial producer is selected only when every
alternative carries at least as much partiality; the weight component and the origin component
decide only among producers of equal totality. There is no separate dominance pass — it is one
comparison of one vector.

#### Scenario: Drop-empties beats throwing unwrap
- **WHEN** a stream element `Stream<Optional<A>> → Stream<B>` has both a total `flatMap` (drop empties)
  producer and a partial `map`+`orElseThrow` producer
- **THEN** extraction selects the `flatMap` producer regardless of which has the lower weight component

#### Scenario: Partial chosen only as the sole producer
- **WHEN** a non-null target field is fed from a nullable source with no declared default
- **THEN** the partial `[requireNonNull]` producer is selected because the Value has no total producer

#### Scenario: Default coalesce dominates requireNonNull
- **WHEN** a crossing has both a total `[coalesce]` (declared default) and a partial `[requireNonNull]`
  producer
- **THEN** extraction selects `[coalesce]` by the totality component, not by weight

## REMOVED Requirements

### Requirement: Deterministic tie-breaking
**Reason**: A tie was resolved by the creation order, which the author cannot see.
**Migration**: See "Equal costs are an ambiguity". Remove one of the methods, or replace the mapping with a method that calls the correct one.

### Requirement: Cost is a lexicographically-ordered vector
**Reason**: The vector has one more component, and no tie-break exists outside it.
**Migration**: See "Cost is a vector of three ordered components".
