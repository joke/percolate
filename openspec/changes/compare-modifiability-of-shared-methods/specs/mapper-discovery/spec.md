# Spec Delta

## ADDED Requirements

### Requirement: Two super-types agree on the marks for modifiability

If two super-types of a mapper declare the same abstract method with different marks for modifiability (see `collection-modifiability`), this SHALL be a compile error, and the error SHALL say so. This SHALL apply to the result, to each parameter and to each part of their types, also where a mark has no effect. The names of the super-types SHALL NOT decide what percolate generates.

#### Scenario: A mark at the result of one declaration
- **WHEN** one interface declares `@Unmodifiable List<A> map(List<A> a)`, and the other one declares `List<A> map(List<A> a)`
- **THEN** the compilation fails for both orders of the names of the interfaces, and the error states that the modifiability is different

#### Scenario: A mark at a parameter of one declaration
- **WHEN** both interfaces declare `@Unmodifiable List<A> map(List<A> a)`, and only one of them marks the parameter as `@Unmodifiable`
- **THEN** the compilation fails with the same error

#### Scenario: A mark at a part of one declaration
- **WHEN** one interface returns `List<@Unmodifiable List<A>>`, and the other one returns `List<List<A>>`
- **THEN** the compilation fails with the same error

#### Scenario: A mark from a type argument
- **WHEN** a mapper extends `First<@Unmodifiable List<A>>`, where `First<T>` declares `T map(List<A> a)`, and an interface that declares `List<A> map(List<A> a)`
- **THEN** the compilation fails with the same error

#### Scenario: A result type below another
- **WHEN** one interface returns `Collection<A>`, and the other one returns `@Unmodifiable List<A>`
- **THEN** the compilation fails with the same error

#### Scenario: Equal marks
- **WHEN** one interface returns `@Unmodifiable List<A>`, and the other one returns `@Immutable List<A>`
- **THEN** the mapper compiles, and the result refuses a change

#### Scenario: Modifiable and no mark
- **WHEN** one interface returns `@Modifiable List<A>`, and the other one returns `List<A>`
- **THEN** the mapper compiles, and the result can be changed

#### Scenario: The mapper declares the method
- **WHEN** the two interfaces have different marks, and the mapper declares `@Unmodifiable List<A> map(List<A> a)` itself
- **THEN** the mapper compiles, and the result refuses a change
