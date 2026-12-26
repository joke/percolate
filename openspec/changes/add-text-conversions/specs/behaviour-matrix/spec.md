# Spec Delta

## ADDED Requirements

### Requirement: The matrix covers texts and numbers

The matrix SHALL contain a row to a text and a row from a text for each type that has a built-in form, and rows with a wrong text. It SHALL contain these conversions for an element, for a value that can be absent, and beside a method of the author. For each number that feeds a `BigInteger` or a `BigDecimal`, it SHALL contain a row.

#### Scenario: A round trip
- **WHEN** a row maps a value to a text, and a second row maps this text back
- **THEN** the second row expects the first value

#### Scenario: A wrong text
- **WHEN** a row maps the text `x` to a `UUID`
- **THEN** the row expects that the generated code throws

#### Scenario: A method is added
- **WHEN** a row maps a `UUID` to a `String`, and a second row adds methods that also give this route
- **THEN** the second row expects the result of the methods
