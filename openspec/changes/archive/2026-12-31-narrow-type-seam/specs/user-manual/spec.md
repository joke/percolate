# Spec Delta

## ADDED Requirements

### Requirement: The migration page shows each question that changes

The migration page SHALL name each question of `ResolveCtx` that no longer exists, and each one whose types or name changed, with its replacement. It SHALL say that `isAssignable` for two types without their nullness is `isAssignableType` now. The page for authors SHALL use only the questions that exist.

#### Scenario: A removed question
- **WHEN** an author of an extension searches the page for `typeElementNamed`, `declaredType`, `isList` or `types()`
- **THEN** the page shows the replacement, as code before and after

#### Scenario: A comparison without the nullness
- **WHEN** an author has a call of `isAssignable` with two `TypeMirror` values
- **THEN** the page says why it is not `isAssignable` with two `TypeUse` values, and names `isAssignableType`

#### Scenario: The examples of the page for authors
- **WHEN** the examples of the page are compiled in the build
- **THEN** none of them takes a type of the compiler out of a `TypeUse` to ask a question
