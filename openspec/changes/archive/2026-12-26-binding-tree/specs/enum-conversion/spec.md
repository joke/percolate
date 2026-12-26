# Spec Delta

## ADDED Requirements

### Requirement: Each enum override has an effect

The processor SHALL report an error for a `@MapEnum` that names an unknown constant of the source or of the target, for two overrides of one source constant, and for an override on a method that does not map an enum to a different enum.

#### Scenario: An unknown source constant
- **WHEN** a method declares `@MapEnum(source = "NOPE", target = "ONE")`, and the source enum has no `NOPE`
- **THEN** the compilation fails, and the error lists the constants of the source enum

#### Scenario: An unknown target constant
- **WHEN** a method declares `@MapEnum(source = "ONE", target = "NOPE")`, and the target enum has no `NOPE`
- **THEN** the compilation fails with an error of percolate, and no invalid code is generated

#### Scenario: A method without an enum
- **WHEN** a method that maps an `Item` to an `Item` declares a `@MapEnum`
- **THEN** the compilation fails

## MODIFIED Requirements

### Requirement: A strategy converts an enum

An `ExpansionStrategy` SHALL convert an enum to a different enum. No stage of the processor SHALL know enums. For a source that is not an enum, the strategy SHALL give no answer and SHALL NOT throw an exception, so that the error names the conversion that is missing.

#### Scenario: Two enums
- **WHEN** the source and the target of a goal are different enums
- **THEN** the strategy offers a rule

#### Scenario: A text for an enum
- **WHEN** a mapper declares `Status map(String tag)`, and no conversion exists
- **THEN** the compilation fails with an error at the mapper, and the processor does not throw
