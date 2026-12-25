# Spec Delta

## ADDED Requirements

### Requirement: The error names the nearest reason

If the return value of a method has no plan, the processor SHALL report one error for the method. It SHALL search from the return value along the rules without a solution, and SHALL use the text of the nearest refusal. A refusal that is only a fallback SHALL be used only if no other one exists. If there is no refusal, the error SHALL name the target and the missing type.

#### Scenario: A refusal in an element
- **WHEN** a conversion with a `@Nullable` result feeds the elements of a null-marked `List`
- **THEN** the error states that the result can be null, and names the target

#### Scenario: No refusal
- **WHEN** no strategy converts an `Instant` to a `Color`
- **THEN** the error names the target and both types

## REMOVED Requirements

### Requirement: Diagnostics walk unsatisfied demands
**Reason**: It describes a walk over values with locations.
**Migration**: See "The error names the nearest reason".

### Requirement: Closest-miss is the deepest unsatisfied port chain
**Reason**: It describes a walk over values with locations.
**Migration**: See "The error names the nearest reason".
