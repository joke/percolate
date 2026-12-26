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

### Requirement: A total rule wins over a partial rule

Totality SHALL be the most significant component of the `Cost` vector. A rule whose subtree contains fewer partial rules SHALL win, independent of weight. A partial rule can throw for a valid input, and percolate selected this risk, for example a blocking read. A conversion that the author declared, for example with a `format`, SHALL NOT be partial. The count SHALL include premises and lambda contents. A rule that handles `null` or an empty `Optional` SHALL NOT be partial.

#### Scenario: A total rule beats a lighter partial one
- **WHEN** a goal has a total rule and a partial rule with a lower weight
- **THEN** extraction selects the total rule

#### Scenario: A partial rule is the only rule
- **WHEN** a `T` target is fed from a `Mono<T>` source and only a blocking read exists
- **THEN** extraction selects the partial rule

### Requirement: Equal costs of two rules are an ambiguity

If two different rules of a goal in the selected plan have the same lowest cost, extraction SHALL report an ambiguity for that goal. It SHALL NOT select by identity, by name, by registration order or by creation order. An equal cost outside the selected plan SHALL have no effect.

#### Scenario: Two conversion methods are equal
- **WHEN** a mapper has `String a(UUID id)` and `String b(UUID id)`, and a `UUID` source feeds a `String` slot
- **THEN** the compilation fails

#### Scenario: The order of the declarations has no effect
- **WHEN** the two methods are declared in the opposite order
- **THEN** the compilation fails with an error that names the same two methods

#### Scenario: An equal cost on a rejected route
- **WHEN** two rules of a goal have equal costs and the plan does not use that goal
- **THEN** no ambiguity is reported

#### Scenario: The selection is repeatable
- **WHEN** the same sources are compiled more than once
- **THEN** each compilation gives the same plan or the same error

#### Scenario: A rule that needs the goal itself
- **WHEN** two goals can use each other without a cost, and only one of them has a different rule
- **THEN** no ambiguity is reported

### Requirement: The plan of least cost does not depend on the reading order

Extraction SHALL find the cheapest plan also if goals can use each other. The order in which it reads goals, premises and rules SHALL NOT have an effect on a cost or on reachability.

#### Scenario: Two goals can use each other
- **WHEN** `A` has a rule without premises with the weight 10 and a rule from `B` with the weight 1, `B` has one rule from `A` with the weight 1, and one rule without a weight needs both
- **THEN** `A` costs 10, `B` costs 11 and the rule costs 21, in each order of its premises

#### Scenario: No rule outside the cycle
- **WHEN** two goals can use each other and neither has a different rule
- **THEN** both are unreachable

### Requirement: The cost has three ordered components

Selection SHALL compare one `Cost` value. Its components SHALL be, in this order: **totality** (fewer partial rules win), **weight** (the lower sum wins), and **origin** (the lower sum wins). At a rule the components add. At a goal the minimum wins. An additional rule SHALL NOT make a plan cheaper in any component. A new preference SHALL be a new component.

#### Scenario: Totality wins over weight
- **WHEN** two rules differ in totality
- **THEN** the rule with fewer partial rules wins, independent of weight

#### Scenario: Weight wins over origin
- **WHEN** a method of the mapper itself needs one more conversion step than a method of a used type
- **THEN** the method of the used type wins

#### Scenario: A rule without a weight
- **WHEN** a rule with the weight 0 is added to a plan
- **THEN** the cost of the plan stays equal or increases

#### Scenario: A declared option does not cause a detour
- **WHEN** a binding declares a `zone`, its source and target have the same type, and a longer route could use the zone
- **THEN** the plan assigns the value directly, and the processor reports that the `zone` has no effect

## MODIFIED Requirements

### Requirement: Origin prefers the mapper itself, then the order of uses

The origin of a call SHALL be 0 for a method of the mapper itself and the one-based position in `uses` for a method of a used type. The origin of each other rule SHALL be 0. No strategy SHALL supply or read the origin.

#### Scenario: A strategy does not know the origin
- **WHEN** the rules of the conversion-method strategy for an own method and for a used method are compared
- **THEN** they have the same weight and no other statement of preference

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

### Requirement: A total producer wins over a partial producer
**Reason**: Replaced by "A total rule wins over a partial rule", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: Equal costs are an ambiguity
**Reason**: Replaced by "Equal costs of two rules are an ambiguity", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: The cheapest plan does not depend on the reading order
**Reason**: Replaced by "The plan of least cost does not depend on the reading order", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: Cost is a vector of three ordered components
**Reason**: Replaced by "The cost has three ordered components", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.
