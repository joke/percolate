# Spec Delta

## ADDED Requirements

### Requirement: A nullable result does not satisfy a non-null demand

The engine SHALL NOT use an operation with a declared result nullness of `NULLABLE` as a direct producer of a `NON_NULL` value. All other combinations SHALL be accepted, including `UNKNOWN` in either position. The rule SHALL use only the declared nullness, and it SHALL apply to each strategy.

#### Scenario: A nullable result is not a direct producer
- **WHEN** a strategy offers a `NULLABLE` result for a `NON_NULL` demand
- **THEN** the operation is not a producer of the demanded value

#### Scenario: A nullable demand accepts each result
- **WHEN** a strategy offers a `NULLABLE` or a `NON_NULL` result for a `NULLABLE` demand
- **THEN** the operation is a producer of the demanded value

#### Scenario: Unknown nullness stays lenient
- **WHEN** a result or a demand has the nullness `UNKNOWN`
- **THEN** the operation is a producer of the demanded value
