# Spec Delta

## ADDED Requirements

### Requirement: An array can be an element

The generated code SHALL treat an array that is an element as one value. It SHALL compile without an unchecked warning, also if the array has a generic element type.

#### Scenario: One array in a list
- **WHEN** each `String` of a `List<String>` feeds a `String[]` of a `List<String[]>`
- **THEN** the result has one array with one element for each string

#### Scenario: Arrays of a generic type
- **WHEN** the target is a `List<Optional<String>[]>`
- **THEN** the generated code compiles with `-Xlint:all -Werror`

### Requirement: A copy inside of a container keeps the declared type

The generated code SHALL give a copy of a container its declared type also where Java has no target type for it.

#### Scenario: Only the inner nullness differs
- **WHEN** a `@Nullable List<List<@Nullable A>>` feeds a `@Nullable List<@Nullable List<@Nullable A>>`
- **THEN** the generated code compiles, and the result holds a copy of each inner list
