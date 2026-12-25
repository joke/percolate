# Spec Delta

## ADDED Requirements

### Requirement: Unit specs cover how collaborators work together

The spec of a unit that combines the answers of two or more collaborators SHALL contain the cases in which one answer changes the meaning of the other one. The collaborators SHALL be mocks. A spec SHALL NOT test each permutation. A defect between two units SHALL get such a case, in addition to a row of the behaviour matrix.

#### Scenario: Two strategies for one goal
- **WHEN** one mocked strategy offers to use the source, and a different one offers to use the declared children
- **THEN** a feature method states which rule stays

#### Scenario: A defect between two units
- **WHEN** a defect appears although the specs of both units pass
- **THEN** the correction adds a case to the unit that combines them
