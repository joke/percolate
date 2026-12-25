# Spec Delta

## ADDED Requirements

### Requirement: Cost compares only rules of one case

The engine SHALL compare the cost of rules only within the case that `mapping-structure` selects. A rule of a different case SHALL NOT be selected, and SHALL NOT cause an ambiguity.

#### Scenario: An additional list method
- **WHEN** `List<C> all(List<A>)` is added to a mapper that maps `List<A>` to `List<C>` by element
- **THEN** the compilation reports no ambiguity between `all` and a built-in step
