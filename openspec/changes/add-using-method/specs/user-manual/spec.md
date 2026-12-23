# Spec Delta

## ADDED Requirements

### Requirement: The manual documents the named conversion method

The conversion-methods page SHALL show `using` with a compiled example and its generated output. It SHALL show the selection between two equal methods and the conversion of a list with a list method. The page for `@Map` SHALL list the member and its conflicts. The solution for an ambiguity SHALL name `using`.

#### Scenario: The reader selects a method
- **WHEN** a reader looks for a way to select one of two equal methods
- **THEN** the page shows a binding with `using` and the generated call

#### Scenario: The reader converts a list
- **WHEN** a reader looks for an element conversion in a list
- **THEN** the page shows a list method that is named in `using`
