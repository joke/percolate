# Spec Delta

## ADDED Requirements

### Requirement: An exception of a strategy names the strategy

If a strategy throws, the processor SHALL report a compile error with the class of the strategy, the method of the mapper and the message of the exception. This includes each `Error`, apart from a `VirtualMachineError` that is not a `StackOverflowError`.

#### Scenario: A null pointer in a strategy
- **WHEN** a third-party strategy throws a `NullPointerException` for a goal
- **THEN** the error names the class of the strategy and the method of the mapper

### Requirement: A strategy declares its options

A strategy SHALL be able to declare each compiler option that it reads, with the values that the option takes. A declared option SHALL be a supported option of the processor, and a value that it does not take SHALL be an error of the compilation.

#### Scenario: A declared option
- **WHEN** a strategy declares `money.scale`
- **THEN** it can read the value through the type seam

#### Scenario: A value that a declared option does not take
- **WHEN** a strategy declares `money.scale` with the values `2` and `4`, and the compiler gets `-Amoney.scale=3`
- **THEN** there is one error that names the option, the value and the values that it takes
