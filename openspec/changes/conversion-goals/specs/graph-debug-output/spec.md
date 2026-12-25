# Spec Delta

## ADDED Requirements

### Requirement: Two views show the goals of a mapper

The full view SHALL show each goal, each rule and each refusal, and SHALL dim the goals and rules without a solution. The plan view SHALL show only the selected rules. Both SHALL be written after the search and only if the debug option is on.

#### Scenario: The plan view
- **WHEN** a goal has three rules with a solution
- **THEN** the plan view shows only the selected one

#### Scenario: A mapper without a plan
- **WHEN** a goal has no solution
- **THEN** the full view is written, and shows this goal and its refusals

## REMOVED Requirements

### Requirement: Bipartite DOT rendering
**Reason**: It describes values and operations of the old graph.
**Migration**: See "Two views show the goals of a mapper". The `transforms` view has no replacement.

### Requirement: Three dumps over the bipartite graph
**Reason**: It describes values and operations of the old graph.
**Migration**: See "Two views show the goals of a mapper". The `transforms` view has no replacement.

### Requirement: The full and plan dumps render inadmissible productions
**Reason**: It describes values and operations of the old graph.
**Migration**: See "Two views show the goals of a mapper". The `transforms` view has no replacement.
