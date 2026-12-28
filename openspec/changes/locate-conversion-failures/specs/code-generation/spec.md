# Spec Delta

## MODIFIED Requirements

### Requirement: Generation does not change a plan

`GenerateStage` (and any phase it invokes) SHALL NOT change a goal, a rule or a plan. It SHALL read the method plans that the earlier stages made. Thus the debug dump shows the plans that `GenerateStage` consumed.

#### Scenario: Generation changes no plan
- **WHEN** `GenerateStage` has run for a mapper
- **THEN** its plans are the same as they were before
