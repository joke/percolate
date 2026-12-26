# Spec Delta

## MODIFIED Requirements

### Requirement: A strategy converts an enum

An `ExpansionStrategy` SHALL convert an enum to a different enum. No stage of the processor SHALL know enums. For a source that is not an enum, this strategy SHALL give no answer and SHALL NOT throw an exception. A `String` feeds an enum by the rules of `text-conversion`.

#### Scenario: Two enums
- **WHEN** the source and the target of a goal are different enums
- **THEN** the strategy offers a rule

#### Scenario: A text for an enum
- **WHEN** a mapper declares `Status map(String tag)`
- **THEN** the target is the constant with the name `tag`, and an unknown name throws at runtime

#### Scenario: A number for an enum
- **WHEN** a mapper declares `Status map(int code)`, and no conversion exists
- **THEN** the compilation fails with an error at the mapper, and the processor does not throw

#### Scenario: An override for a text
- **WHEN** a method that maps a `String` to an enum declares a `@MapEnum`
- **THEN** the compilation fails, because the override has no effect
