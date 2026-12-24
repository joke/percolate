# Spec Delta

## ADDED Requirements

### Requirement: An operation with a nullable result does not produce a non-null value

The engine SHALL NOT use an operation with a declared result nullness of `NULLABLE` as a direct producer of a `NON_NULL` value. All other combinations SHALL be accepted. The rule SHALL use only the declared nullness, and it SHALL apply to each strategy. The engine SHALL record the refusal on the demanded value.

#### Scenario: A nullable result is not a direct producer
- **WHEN** a strategy offers a `NULLABLE` result for a `NON_NULL` demand
- **THEN** the operation is not a producer of the demanded value, and the refusal is recorded on that value

#### Scenario: A nullable demand accepts each result
- **WHEN** a strategy offers a `NULLABLE` or a `NON_NULL` result for a `NULLABLE` demand
- **THEN** the operation is a producer of the demanded value

## REMOVED Requirements

### Requirement: A nullable result does not satisfy a non-null demand

**Reason**: `UNKNOWN` is removed, so a scenario of this requirement is not valid any more.

**Migration**: See "An operation with a nullable result does not produce a non-null value".
