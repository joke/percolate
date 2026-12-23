# Spec Delta

## ADDED Requirements

### Requirement: An ambiguity is a compile error that names its routes

The processor SHALL report one error for each ambiguous value of the selected plan, and SHALL NOT generate the mapper. The error SHALL name the mapper method, the target, the type of the value and each equal route. For a method call it SHALL name the method and its declaring type. The error SHALL be transient, as a missing plan is, so its position is the mapper type. A method without a plan SHALL give no ambiguity error.

#### Scenario: The message names both methods
- **WHEN** `a(UUID)` and `b(UUID)` are equal for the target `name`
- **THEN** the error is at the mapper type and names the target `name`, `a` and `b`

#### Scenario: A shared value is reported one time
- **WHEN** two parts of the plan use the same ambiguous value
- **THEN** one error is reported

#### Scenario: No plan exists
- **WHEN** a method has no plan and contains two equal producers
- **THEN** only the error about the missing plan is reported
