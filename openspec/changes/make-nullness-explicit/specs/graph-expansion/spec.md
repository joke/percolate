# Spec Delta

## ADDED Requirements

### Requirement: A null-safe mapping has the binding of its owner

The content of a null-safe mapping SHALL be expanded with the declared bindings and inputs of the target that owns the mapping. Its only mapped source SHALL be the source of the owner, with the nullness `NON_NULL`.

#### Scenario: The declared children stay visible
- **WHEN** a nullable mapper method assembles a bean from declared bindings
- **THEN** the content of the null-safe mapping assembles the same declared children

#### Scenario: The expansion ends
- **WHEN** a null-safe mapping is expanded and no conversion exists
- **THEN** its content contains no further null-safe mapping of the same source, and the expansion ends

## MODIFIED Requirements

### Requirement: A nullable result does not satisfy a non-null demand

The engine SHALL NOT use an operation with a declared result nullness of `NULLABLE` as a direct producer of a `NON_NULL` value. All other combinations SHALL be accepted, including `UNKNOWN` in either position. The rule SHALL use only the declared nullness, and it SHALL apply to each strategy. The engine SHALL record the refusal on the demanded value.

#### Scenario: A nullable result is not a direct producer
- **WHEN** a strategy offers a `NULLABLE` result for a `NON_NULL` demand
- **THEN** the operation is not a producer of the demanded value, and the refusal is recorded on that value

#### Scenario: A nullable demand accepts each result
- **WHEN** a strategy offers a `NULLABLE` or a `NON_NULL` result for a `NULLABLE` demand
- **THEN** the operation is a producer of the demanded value

#### Scenario: Unknown nullness stays lenient
- **WHEN** a result or a demand has the nullness `UNKNOWN`
- **THEN** the operation is a producer of the demanded value
