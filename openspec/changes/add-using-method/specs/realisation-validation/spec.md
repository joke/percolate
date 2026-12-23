# Spec Delta

## ADDED Requirements

### Requirement: The cycle check reads the argument of a named method

The check for an endless cycle between mapper methods SHALL treat the call of a named method as a call that reads a part if the source path of its argument contains an accessor.

#### Scenario: Recursion through a named method is valid
- **WHEN** `map` calls `all` with `n.children` through `using`, and `all` calls `map` for each element
- **THEN** no cycle error is reported

#### Scenario: A cycle of whole parameters
- **WHEN** two methods name each other in `using` and each passes its whole parameter
- **THEN** the compilation fails with one error that names both methods
