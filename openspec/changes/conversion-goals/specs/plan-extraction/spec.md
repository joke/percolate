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
