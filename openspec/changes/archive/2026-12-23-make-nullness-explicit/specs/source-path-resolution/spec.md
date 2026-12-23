# Spec Delta

## ADDED Requirements

### Requirement: A nullable step makes the path nullable

If a step of a source path is `NULLABLE`, each later step SHALL be `NULLABLE`. The generated code SHALL give `null` for the path if that step is `null`, and SHALL NOT throw. A primitive value after a nullable step SHALL have its wrapper type. The rule SHALL apply to getters, accessor methods and fields.

#### Scenario: A nullable step feeds a nullable target
- **WHEN** the source is `s.u.a`, `getU()` is `@Nullable`, and the target is `@Nullable`
- **THEN** the generated code gives `null` when `getU()` returns `null`

#### Scenario: A nullable step feeds a non-null target
- **WHEN** the source is `s.u.a`, `getU()` is `@Nullable`, the target is non-null, and the binding has no default
- **THEN** the compilation fails

#### Scenario: A nullable step with a default
- **WHEN** the same binding declares a `defaultValue`
- **THEN** the target gets the default when `getU()` returns `null`

#### Scenario: A primitive after a nullable step
- **WHEN** the source is `s.u.count`, `getU()` is `@Nullable`, and `getCount()` returns `int`
- **THEN** the value of the path is a `@Nullable Integer`

#### Scenario: A path without a nullable step
- **WHEN** no step of the path is `NULLABLE`
- **THEN** the generated code is a plain chain of accessors
