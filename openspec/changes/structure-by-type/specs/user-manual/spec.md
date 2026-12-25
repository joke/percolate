# Spec Delta

## ADDED Requirements

### Requirement: The manual shows how the types decide a mapping

The manual SHALL have one page with the cases of `mapping-structure` in their order, with one compiled example for each case. It SHALL show the method for a flattened list. The migration page SHALL list each mapping that changes, and SHALL name the changes without a compile error first.

#### Scenario: A reader predicts a mapping
- **WHEN** a reader has two types and wants to know the result
- **THEN** the page gives the first case that applies and an example of it

#### Scenario: A reader flattens a list
- **WHEN** a reader looks for `List<List<A>>` to `Set<B>`
- **THEN** the page shows a method of the author for it
