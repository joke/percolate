# Spec Delta

## ADDED Requirements

### Requirement: Different marks at a part of the result of a called method

If two super-types declare one callable method with different marks at a part of the result, percolate SHALL trust none of these marks. It SHALL copy this part if it can map the parts one by one, so that the target gets what its own mark asks for. A result that can be used as the target SHALL be used as it is, as for one declaration. This SHALL NOT cause an error or a warning. The names of the super-types SHALL NOT decide what the target gets.

#### Scenario: The target asks for an unmodifiable part
- **WHEN** a used type inherits `Set<@Unmodifiable List<A>> read(Box b)` and `Set<List<A>> read(Box b)` from two interfaces, and `read` feeds a `List<@Unmodifiable List<A>>`
- **THEN** each inner list of the target is a copy that refuses a change, for both orders of the names of the interfaces

#### Scenario: The target asks for a part that can be changed
- **WHEN** the same method feeds a `List<List<A>>`
- **THEN** each inner list of the target is a copy that can be changed, for both orders of the names of the interfaces

#### Scenario: Equal marks
- **WHEN** both declarations return `Set<@Unmodifiable List<A>>`, and the method feeds a `List<@Unmodifiable List<A>>`
- **THEN** percolate passes on each inner list

#### Scenario: A result that has the type of the target
- **WHEN** both declarations return a `List<List<A>>` with a different mark at the inner list, and the method feeds a `List<@Unmodifiable List<A>>`
- **THEN** the target gets the result of the method as it is, for both orders of the names of the interfaces

#### Scenario: A mark at the result itself
- **WHEN** only one of the two declarations returns `@Unmodifiable List<A>`, and the other one returns `List<A>`
- **THEN** the mapper compiles, and the target gets the result of the method as it is, for both orders of the names of the interfaces
