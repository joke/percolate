# Spec Delta

## ADDED Requirements

### Requirement: The page for authors explains the reverse of a branch

The page for extension authors SHALL say that the statement about the reverse applies to an option and to a branch, and what a branch without a statement gives.

#### Scenario: A reader with branches
- **WHEN** an author writes a reader that declares branches
- **THEN** the page says how the reader states their reverse, and that a branch without a statement is a compile error in a reverse
