# Spec Delta

## ADDED Requirements

### Requirement: A parse with a declared format is a normal conversion

The parsing of a text with a `format` that the binding declares SHALL NOT be a partial operation. Its weight SHALL decide against other routes, as for each conversion.

#### Scenario: An unrelated method in the mapper
- **WHEN** a binding with a `format` maps a `String` to a `LocalDate`, and the mapper has a method `LocalDateTime x(String s)`
- **THEN** the generated code parses the text with the format, and does not call `x`

#### Scenario: A method for the complete conversion
- **WHEN** the mapper has a method `LocalDate x(String s)` for the same binding
- **THEN** the method wins, and the processor reports that the `format` has no effect

#### Scenario: A legacy date
- **WHEN** a binding with a `format` maps a `String` to a `java.util.Date`
- **THEN** the parse is not a partial operation
