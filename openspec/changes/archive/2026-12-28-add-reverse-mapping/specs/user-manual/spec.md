# Spec Delta

## ADDED Requirements

### Requirement: The manual documents the reverse of a method

The user manual SHALL describe `@Reverse`: the selection of the first method, the derived declaration for each declaration, the own declarations that win, the errors and the limits. It SHALL say that a round trip can lose a value without a message. Its examples SHALL come from compiled fixtures.

#### Scenario: The limits
- **WHEN** a reader opens the page
- **THEN** it names a `List` that goes into a `Set`, a date `format` without a time, a `defaultValue` and a method of the author

#### Scenario: A break by a new method
- **WHEN** a reader opens the page
- **THEN** it says that a second candidate makes a `@Reverse` without a name fail, and that the name corrects this
