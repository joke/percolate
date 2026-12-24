# Spec Delta

## ADDED Requirements

### Requirement: The plan is calculated one time

The processor SHALL extract the plan of a mapper exactly one time, after the expansion and before the first validation of the plan. The validation, the code generation and the debug output SHALL read this plan. If the debug output is off, its stages SHALL NOT calculate anything.

#### Scenario: All stages read one plan
- **WHEN** a mapper passes through all stages after the expansion
- **THEN** each stage reads the same plan object, and only one stage calls the extraction

## MODIFIED Requirements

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
