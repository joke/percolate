# Spec Delta

## MODIFIED Requirements

### Requirement: A default is a value of the target type

The text of a `defaultValue` SHALL be a literal of the target type if a form exists for this type (see `text-conversion`). If no form exists, percolate SHALL convert the text as a `String` source with the options of the binding. In all other cases the compilation SHALL fail.

#### Scenario: A number
- **WHEN** a `@Nullable String` feeds an `int` through a method, and the binding declares `defaultValue = "5"`
- **THEN** a `null` source gives 5, and the method is not called

#### Scenario: A target without a literal
- **WHEN** the target is a `Money` without a form, and the mapper has `Money parse(String s)`
- **THEN** the default is the result of `parse` for the text

#### Scenario: A date with a format
- **WHEN** a `@Nullable LocalDate` feeds a `LocalDate`, and the binding declares `defaultValue = "01.01.20"` and `format = "dd.MM.yy"`
- **THEN** a `null` source gives 2020-01-01

#### Scenario: An enum
- **WHEN** a `@Nullable Status` feeds a `Status`, and the binding declares `defaultValue = "ACTIV"`, which is no constant
- **THEN** the compilation fails, also if the mapper has the method `Status parse(String s)`

#### Scenario: A decimal number
- **WHEN** a `@Nullable BigDecimal` feeds a `BigDecimal`, and the binding declares `defaultValue = "1.50"`
- **THEN** a `null` source gives the value `1.50` with two digits after the point
