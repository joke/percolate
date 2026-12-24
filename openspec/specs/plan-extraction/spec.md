# Plan Extraction Spec

## Purpose

This spec defines cheapest-plan selection over the bipartite `Value`/`Operation` graph: the bottom-up
cost calculation (minimum over a Value's producers, weight plus the sum over an Operation's ports),
totality dominance (a total producer always beats a partial one, before cost), the report of equal
costs as an ambiguity, recursion through scope-owning Operations into their child plans, and the read-only
single-producer plan view that code generation consumes. It replaces the former `PlanView` selection
requirements and the Dijkstra cost oracle: extraction never walks losing producers, so no pruning
pass is required.

## Requirements

### Requirement: Bottom-up cost extraction

The processor SHALL select the plan via a single bottom-up **minimum-cost hyperpath** fold over the
bipartite graph: the cost of a `Value` is the **minimum** `Cost` over its producer `Operation`s; the
cost of an `Operation` is its own `Cost` **combined with the sum** of the costs of all its port
`Value`s (plus the child return-root cost for a scope-owning Operation). The fold SHALL use no
shortest-path oracle: the cost through an n-ary `Operation` sums all ports, never minimises over one.
A `Value` with no producer is a base case (`Cost.ZERO`) **only when it is a `LEAF`** (a parameter
root or a container element root); **every other** producerless `Value` is `Cost.INFINITE` —
including a multi-segment `ACCESS` source demand whose accessor never matched. This one fold subsumes
satisfaction: there is **no separate SAT pass** (see ADDED "Reachability is derived from cost").

#### Scenario: Operation cost sums all ports
- **WHEN** an `Operation` with weight `w` has ports fed by Values costing `a` and `b`
- **THEN** the Operation's cost weight component is `w + a + b`

#### Scenario: OR resolution picks the cheapest producer
- **WHEN** a `Value` has two producers whose total costs differ
- **THEN** the extracted plan records the cheaper producer as the Value's chosen producer

#### Scenario: Unreachable producers never participate
- **WHEN** a `Value` has one reachable (finite-cost) and one unreachable (`Cost.INFINITE`) producer
- **THEN** the unreachable producer is never chosen, independent of its weight component

#### Scenario: A failed accessor chain is unreachable, not vacuously reachable
- **WHEN** a multi-segment `ACCESS` source demand acquires no accessor producer (no resolver matched)
- **THEN** its cost is `Cost.INFINITE` (it is not a base case, because it is not a `LEAF`), so any
  Operation depending on it is unreachable

### Requirement: Extraction is rooted at the seeded return Values

Plan extraction SHALL root its per-method extraction at the **seeded return `Value`s** recorded during
expansion (`graph-expansion`), not at every `Value` whose location is the empty return path. A typed
conversion way-point minted at the return location (a `Stream<E>` minted while producing a `List<E>`
root) SHALL be treated as an ordinary intermediate — costed by the same minimum-cost fold and
selectable only as a port of some producer — and SHALL NOT seed an independent extraction root. This
changes neither the cost fold nor the cost-derived reachability rule; it fixes only **which** Values
are top-level roots.

#### Scenario: Only the seeded root seeds extraction
- **WHEN** a method returns `List<E>` and over-emission minted `Stream<E>` and `Set<E>` Values at the same return location
- **THEN** extraction is rooted only at the seeded `List<E>` Value; the `Stream<E>` participates solely as the `collect` producer's port, and an unreachable `Set<E>` is simply absent from the plan rather than an independent root

#### Scenario: Same-location intermediate is still costed normally
- **WHEN** the seeded `List<E>` root's chosen producer is `collect` whose port is a same-location `Stream<E>`
- **THEN** the `Stream<E>` Value's cost contributes to the root's cost through the ordinary `⊗` combination, exactly as any other port would

### Requirement: A total producer wins over a partial producer

Totality SHALL be the most significant component of the `Cost` vector. A producer whose subtree contains fewer partial Operations SHALL win, independent of weight. A partial Operation can throw for a valid input, and percolate selected this risk, for example a blocking read. A conversion that the author declared, for example with a `format`, SHALL NOT be partial. The count SHALL include ports and child plans. An Operation that handles `null` or an empty `Optional` SHALL NOT be partial.

#### Scenario: A total producer beats a lighter partial one
- **WHEN** a Value has a total producer and a partial producer with a lower weight
- **THEN** extraction selects the total producer

#### Scenario: A partial producer is the only producer
- **WHEN** a `T` target is fed from a `Mono<T>` source and only a blocking read exists
- **THEN** extraction selects the partial producer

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

### Requirement: Extracted plan is a read-only single-producer view

Extraction SHALL produce a read-only plan view over the underlying graph. Every `Value` present in
the plan SHALL expose exactly one chosen producer `Operation`; every `Operation` present SHALL have
all of its ports present. The view SHALL NOT mutate the underlying graph: losing producers and their
subgraphs remain in the graph, unselected. Code generation consumes only this view.

#### Scenario: In-plan Value has exactly one producer
- **WHEN** code generation asks an in-plan Value for its producer
- **THEN** exactly one Operation is returned, with no shared-codegen or label-based inference

#### Scenario: Losing subgraph is not mutated
- **WHEN** extraction resolves an OR between two constructors
- **THEN** the losing constructor Operation and its exclusive ports remain in the underlying graph
  and are absent from the plan view

### Requirement: Extraction recurses through scope-owning Operations

For an `Operation` with an element edge (container element mapping), extraction SHALL treat the result in the child
scope as one more input: the Operation is selectable only if its ports and that result are reachable, its cost contains the
cost of that result, and the child plan is extracted by the same recursion rooted at that result. A child scope can have more
than one result, and each of them has its own plan.

#### Scenario: Child plan extracted with the parent
- **WHEN** a `map` Operation with a child scope is chosen for `List<A> → List<B>`
- **THEN** the plan view contains the extracted plan of the result that its element edge comes from

#### Scenario: A result that no chosen operation needs is not in the plan
- **WHEN** `map` and `flatMap` use the same child scope and `map` is chosen
- **THEN** the plan contains the result for `map` and not the result for `flatMap`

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

### Requirement: The plan is calculated one time

The processor SHALL extract the plan of a mapper exactly one time, after the expansion and before the first validation of the plan. The validation, the code generation and the debug output SHALL read this plan. If the debug output is off, its stages SHALL NOT calculate anything.

#### Scenario: All stages read one plan
- **WHEN** a mapper passes through all stages after the expansion
- **THEN** each stage reads the same plan object, and only one stage calls the extraction
