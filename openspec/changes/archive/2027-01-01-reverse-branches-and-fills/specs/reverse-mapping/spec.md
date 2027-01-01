# Spec Delta

## MODIFIED Requirements

### Requirement: Some declarations cannot be reversed

The compilation SHALL fail if the first method has a `@MapSubtype` or a `@MapAll` with `over`, and if two declarations name a reverse for one method. The levels of `@Unmapped` and the names of ambient parameters of the first method SHALL NOT apply to the reverse method.

#### Scenario: Branches
- **WHEN** the first method has `@MapSubtype`
- **THEN** the compilation fails, and the error names `@MapSubtype`

#### Scenario: A second object
- **WHEN** the first method has `@MapAll` with `over`
- **THEN** the compilation fails, and the error says that the mapping reads two objects

#### Scenario: A second object from a third-party annotation
- **WHEN** the reader of a third-party annotation declares a mapping of equal names over a second object, and a method is the reverse of it
- **THEN** the compilation fails, and the error does not name `@MapAll`

#### Scenario: A level
- **WHEN** the first method has `@Unmapped(target = IGNORE)`
- **THEN** the reverse method uses its own level
