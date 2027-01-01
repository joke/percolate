# Spec Delta

## ADDED Requirements

### Requirement: A reader states what a branch becomes in a reverse

A reader SHALL be able to state for each branch the same as for an option: it is replaced by a different branch in the reverse direction, it is dropped, or it cannot be reversed, with a reason. A reverse of a method with a branch without such a statement SHALL fail.

#### Scenario: A replaced branch
- **WHEN** the reader of a third-party annotation states a replacement for a branch, and a method is the reverse of the method with this branch
- **THEN** the reverse method has the replacement as a branch, after its own branches

#### Scenario: A dropped branch
- **WHEN** a reader states that a branch is dropped
- **THEN** the reverse method has no branch because of it, and the compilation does not fail because of it

#### Scenario: A reason
- **WHEN** a reader states that a branch cannot be reversed
- **THEN** the compilation fails with this reason at the declaration of the reverse

#### Scenario: Several branches with the same reason
- **WHEN** a method has three branches, and the reader states the same reason for each of them
- **THEN** the error appears one time

#### Scenario: No statement
- **WHEN** a branch of a third-party reader has no statement
- **THEN** the compilation fails, and the error names no annotation for the branch
