# Spec Delta

## ADDED Requirements

### Requirement: A child scope can have the binding of its owner

An operation SHALL be able to declare that its child scope uses the bindings and the inputs of the target that owns the operation. The only mapped source of that scope SHALL be the present value of the source of the owner, with the nullness `NON_NULL`. A child scope without this declaration SHALL have no bindings.

#### Scenario: The declared children stay visible
- **WHEN** a nullable mapper method assembles a bean from declared bindings
- **THEN** the content of the null-safe mapping assembles the same declared children

#### Scenario: The expansion ends
- **WHEN** a null-safe mapping is expanded and no conversion exists
- **THEN** its content contains no further null-safe mapping of the same source, and the expansion ends

### Requirement: An operation that takes over a binding is its only user

If an operation with such a child scope lands at a target, no other operation that uses only the binding of that target SHALL land there. These are the operations that have only sub-target ports or no port. The rule SHALL NOT read a nullness, and the order of the strategies SHALL have no effect.

#### Scenario: A direct assembly does not compete
- **WHEN** a null-safe mapping lands at a nullable return value with declared children
- **THEN** no constructor, builder or setter assembly lands at that return value outside the mapping

#### Scenario: A method that reads the source still competes
- **WHEN** a null-safe mapping lands at a target, and a method accepts the `NULLABLE` source
- **THEN** the call of the method lands at the target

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
