# Spec Delta

## ADDED Requirements

### Requirement: The manual documents the conversions of texts and numbers

The manual SHALL have a page for the built-in conversions of texts and numbers, in the module of their strategies. It SHALL have a table with the code for each type and direction, and compiled examples with their generated code. It SHALL say at the start that a wrong text throws at runtime. Each page that says that such a type needs a method, or has no literal, SHALL be correct.

#### Scenario: A check of the text
- **WHEN** a reader does not want an exception for a wrong text
- **THEN** the page shows a method for the pair, and says that it wins

#### Scenario: A property changes its type
- **WHEN** a reader wants to know what occurs if a source property changes from `long` to `String`
- **THEN** the page says that the mapper still compiles, and the page for `@MapAll` refers to it

#### Scenario: A missing conversion
- **WHEN** a reader searches for the conversion of a text to a `boolean`, or of a `BigDecimal` to an `int`
- **THEN** the page says that percolate does not have it, and gives the reason

### Requirement: The manual documents an own text form

The page about extensions SHALL show a compiled form for a type of a third party with all three answers, and a mapper that uses it for a source, a target and a `constant`. The migration page SHALL name the removal of `LiteralCoercion` and the changed meaning of a `defaultValue`.

#### Scenario: A strategy that used the removed class
- **WHEN** an author reads the migration page
- **THEN** it shows how a strategy gets a literal from the forms

#### Scenario: A default through a method
- **WHEN** a reader has a `defaultValue` for a `BigDecimal` and a method from `String` to `BigDecimal`
- **THEN** the migration page says that the method is not called for the default any more
