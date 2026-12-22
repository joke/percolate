# Spec Delta

## ADDED Requirements

### Requirement: A method position is nullable by its declaration or by its type argument

The nullness of a return or parameter position of a mapper method or a conversion method SHALL be nullable if the declared type or the resolved type carries a nullable annotation. If neither type carries one, the scope of the declaration SHALL decide, as for a method without type variables.

#### Scenario: The declaration is nullable
- **WHEN** a base type declares `@Nullable T map(S source)` and the mapper supplies `CustomerView` for `T`
- **THEN** the return position is nullable

#### Scenario: The type argument is nullable
- **WHEN** a base type declares `T map(S source)` and the mapper supplies `@Nullable CustomerView` for `T`
- **THEN** the return position is nullable

#### Scenario: Neither is annotated
- **WHEN** neither the declared type nor the type argument is annotated and the base type is in a null-marked scope
- **THEN** the return position is non-null
