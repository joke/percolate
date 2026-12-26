# Spec Delta

## ADDED Requirements

### Requirement: The manual documents the mapping of equal names

The manual SHALL have a page for `@MapAll` in the module of its reader, next to the page for `@Map`. It SHALL show compiled examples with their generated code for one source, for two sources with a resolved duplicate, and for a nested target. Each page that says that percolate does not map by name SHALL name `@MapAll` as the declaration for it.

#### Scenario: A class gets a new property
- **WHEN** a reader wants to know what occurs if a class gets a new property
- **THEN** the page says for the source and for the target if the mapper compiles, and which value is used

#### Scenario: A duplicate
- **WHEN** a reader gets the error for a property with two sources
- **THEN** the page shows the `@Map` that resolves it, and says why the order does not decide

#### Scenario: The limits
- **WHEN** a reader reads the page
- **THEN** it says that nested objects are not filled, and that percolate does not report a property of the source that nothing reads
