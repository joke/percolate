# Spec Delta

## MODIFIED Requirements

### Requirement: Scope-ownership invariant for containers

Only an element edge SHALL cross a container child-scope boundary, from the result for each element to the
container Operation (see `graph-model` "Scope tree and child-scope ownership"). This replaces the former
strictly-linear REALISED-chain invariant.

#### Scenario: Element values stay inside the child scope
- **WHEN** the child plan for an element mapping is extracted
- **THEN** every vertex it contains belongs to the child scope, and the parent plan references it
  only through the element edge
