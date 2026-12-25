# Spec Delta

## ADDED Requirements

### Requirement: A strategy converts an enum

An `ExpansionStrategy` SHALL convert an enum to a different enum. No stage of the processor SHALL know enums. For a source that is not an enum, the strategy SHALL give a refusal and SHALL NOT throw an exception.

#### Scenario: Two enums
- **WHEN** the source and the target of a goal are different enums
- **THEN** the strategy offers a rule

#### Scenario: A text for an enum
- **WHEN** a mapper declares `Status map(String tag)`, and no conversion exists
- **THEN** the compilation fails with an error at the mapper, and the processor does not throw

## REMOVED Requirements

### Requirement: Enum conversion is realised as a graph-expansion strategy
**Reason**: The strategy reads its source from the goal and needs no type variable.
**Migration**: See "A strategy converts an enum".

### Requirement: A non-enum grounded source is refused, not thrown
**Reason**: There is no bound of a type variable.
**Migration**: See "A strategy converts an enum".
