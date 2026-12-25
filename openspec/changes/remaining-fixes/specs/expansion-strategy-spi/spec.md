# Spec Delta

## ADDED Requirements

### Requirement: An exception of a strategy names the strategy

If a strategy throws an exception, the processor SHALL report a compile error with the class of the strategy, the method of the mapper and the message of the exception.

#### Scenario: A null pointer in a strategy
- **WHEN** a third-party strategy throws a `NullPointerException` for a goal
- **THEN** the error names the class of the strategy and the method of the mapper

### Requirement: A strategy declares its options

A strategy SHALL be able to declare the names of the compiler options that it reads.

#### Scenario: A declared option
- **WHEN** a strategy declares `money.scale`
- **THEN** it can read the value through the type seam
