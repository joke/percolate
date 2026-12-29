# Spec Delta

## ADDED Requirements

### Requirement: A named method reads the parameters that it gets by name

If a method is named in `using` without a `source`, percolate SHALL treat each parameter of the mapper method with the name of one of its parameters as read, with all properties.

#### Scenario: Both parameters
- **WHEN** a binding declares `using = "label"` without a `source`, and `label` has the parameters `account` and `settings`
- **THEN** no property of `account` and `settings` is reported as unread

#### Scenario: One parameter
- **WHEN** the mapper method also has the parameter `theme`, and nothing reads it
- **THEN** percolate reports `theme` with the level of the source
