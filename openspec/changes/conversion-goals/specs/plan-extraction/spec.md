# Spec Delta

## ADDED Requirements

### Requirement: The cheapest rule of a goal is selected

The cost of a rule SHALL be its own cost and the sum of the costs of its premises. The cost of a goal SHALL be the lowest cost of its rules. A rule with a premise that has no solution SHALL have no cost and SHALL NOT be selected. The plan of a method SHALL contain exactly one rule for each goal that it uses.

#### Scenario: Two chains
- **WHEN** one chain of conversions needs two steps and a different one needs three
- **THEN** the plan contains the chain with two steps

#### Scenario: A premise without a solution
- **WHEN** the cheapest rule of a goal has a premise that no strategy can solve
- **THEN** the plan contains the next rule of this goal

## REMOVED Requirements

### Requirement: Bottom-up cost extraction
**Reason**: It describes values, operations and scopes of the old graph.
**Migration**: See "The cheapest rule of a goal is selected".

### Requirement: Extraction is rooted at the seeded return Values
**Reason**: It describes values, operations and scopes of the old graph.
**Migration**: See "The cheapest rule of a goal is selected".

### Requirement: Extracted plan is a read-only single-producer view
**Reason**: It describes values, operations and scopes of the old graph.
**Migration**: See "The cheapest rule of a goal is selected".

### Requirement: Extraction recurses through scope-owning Operations
**Reason**: It describes values, operations and scopes of the old graph.
**Migration**: See "The cheapest rule of a goal is selected".

### Requirement: Reachability is derived from cost
**Reason**: It describes values, operations and scopes of the old graph.
**Migration**: See "The cheapest rule of a goal is selected".

## MODIFIED Requirements

### Requirement: A total producer wins over a partial producer

Totality SHALL be the most significant component of the `Cost` vector. A rule whose subtree contains fewer partial rules SHALL win, independent of weight. A partial rule can throw for a valid input, and percolate selected this risk, for example a blocking read. A conversion that the author declared, for example with a `format`, SHALL NOT be partial. The count SHALL include premises and lambda contents. A rule that handles `null` or an empty `Optional` SHALL NOT be partial.

#### Scenario: A total producer beats a lighter partial one
- **WHEN** a Value has a total producer and a partial producer with a lower weight
- **THEN** extraction selects the total producer

#### Scenario: A partial producer is the only producer
- **WHEN** a `T` target is fed from a `Mono<T>` source and only a blocking read exists
- **THEN** extraction selects the partial producer

### Requirement: Equal costs are an ambiguity

If two different rules of a goal in the selected plan have the same lowest cost, extraction SHALL report an ambiguity for that goal. It SHALL NOT select by identity, by name, by registration order or by creation order. An equal cost outside the selected plan SHALL have no effect.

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

Extraction SHALL find the cheapest plan also if goals can use each other. The order in which it reads goals, premises and rules SHALL NOT have an effect on a cost or on reachability.

#### Scenario: Two values can produce each other
- **WHEN** `A` has a producer from a leaf with the weight 10 and a producer from `B` with the weight 1, `B` has one producer from `A` with the weight 1, and one Operation without a weight needs both
- **THEN** `A` costs 10, `B` costs 11 and the rule costs 21, in each order of its premises

#### Scenario: No producer outside the cycle
- **WHEN** two values can produce each other and neither has a different producer
- **THEN** both are unreachable

### Requirement: Cost is a vector of three ordered components

Selection SHALL compare one `Cost` value. Its components SHALL be, in this order: **totality** (fewer partial rules win), **weight** (the lower sum wins), and **origin** (the lower sum wins). At a rule the components add. At a goal the minimum wins. An additional rule SHALL NOT make a plan cheaper in any component. A new preference SHALL be a new component.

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
