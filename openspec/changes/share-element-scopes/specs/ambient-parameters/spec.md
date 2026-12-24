# Spec Delta

## MODIFIED Requirements

### Requirement: Each access to an @Ambient parameter uses its one declaration

A parameter is declared one time. Thus a declared source path and a request by name SHALL each materialise a `Value` at the location of that declaration, in the scope that requests it. In one scope, both SHALL give the identical `Value`. A `Dep` edge that feeds a port SHALL NOT cross a scope boundary.

#### Scenario: Both access paths resolve to the declaration's one location

- **WHEN** the parameter is reached once by name from a child scope and once by a source path in its own scope
- **THEN** each materialises a `Value` at that declaration's location, in its own requesting scope
