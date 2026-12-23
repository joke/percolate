# Spec Delta

## ADDED Requirements

### Requirement: The manual documents the selection by cost

The conversion-methods page SHALL state that the lowest cost wins, that the mapper itself and then the order of `uses` decide at equal cost, and that a remaining tie is a compile error. It SHALL show the error and a solution. The migration section SHALL name the changes for mapper authors and for strategy authors.

#### Scenario: The reader resolves an ambiguity
- **WHEN** a reader looks for the ambiguity error
- **THEN** the page shows two equal methods, the error text and a solution

#### Scenario: A strategy author migrates
- **WHEN** a reader looks for `priority()`
- **THEN** the migration section states that a weight replaces it
