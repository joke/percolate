# Spec Delta

## ADDED Requirements

### Requirement: The use of a type says if it can be changed

The value for the use of a type SHALL say for the type and for each part of it if it is modifiable, unmodifiable or an unmodifiable view. The equality of two uses SHALL ignore this. A strategy SHALL NOT read an annotation to find it.

#### Scenario: A marked type
- **WHEN** a strategy examines the target `@Unmodifiable List<A>`
- **THEN** the value says that the list is unmodifiable

#### Scenario: Equality
- **WHEN** two uses differ only in a mark
- **THEN** they are equal, and one fits the other

#### Scenario: A supertype
- **WHEN** a strategy asks for a marked `ArrayList<A>` as a `List`
- **THEN** the result has the same mark
