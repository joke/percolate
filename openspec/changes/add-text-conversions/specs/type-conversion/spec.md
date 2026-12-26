# Spec Delta

## ADDED Requirements

### Requirement: A number feeds BigInteger and BigDecimal

An integer type SHALL feed a `BigInteger` and a `BigDecimal`, and a `BigInteger`, a `double` and a `float` SHALL feed a `BigDecimal`. The wrapper types SHALL feed them in the same way. A `float` SHALL give the decimal value of its own shortest text, and not that of the `double` with the same value. An infinite number and NaN SHALL cause an exception at runtime.

#### Scenario: An integer
- **WHEN** an `Integer` with the value 5 feeds a `BigDecimal`
- **THEN** the target is `5`, and the route does not use a `double`

#### Scenario: A float
- **WHEN** the `float` 0.1 feeds a `BigDecimal`
- **THEN** the target is `0.1`

#### Scenario: Not a number
- **WHEN** a `double` that is NaN feeds a `BigDecimal`
- **THEN** the mapper throws

#### Scenario: The opposite direction
- **WHEN** a `BigDecimal` feeds an `int`, and no method converts it
- **THEN** the compilation fails
