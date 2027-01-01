# Spec Delta

## MODIFIED Requirements

### Requirement: A mark never refuses a mapping

A mark SHALL NOT cause an error or a warning, except for different marks in two super-types (see `mapper-discovery`). It SHALL NOT select or exclude a method. The result of a method of the author SHALL be used as it is, also for a target that is marked as unmodifiable. A mark at a type that percolate cannot wrap SHALL not wrap it. At the top of a source and a target, such a mark SHALL have no effect. As a part, a mark at an interface or a class with type arguments can lead to a mapping of each element with equal values.

#### Scenario: A method for the pair
- **WHEN** a mapper has `List<C> all(List<A> a)`, and a `List<A>` feeds an `@Unmodifiable List<C>`
- **THEN** the generated code calls `all` and uses its result directly

#### Scenario: A class as the target
- **WHEN** a mapper declares `@Unmodifiable ArrayList<A> m(ArrayList<A> s)`
- **THEN** the mapper compiles as without the annotation

#### Scenario: A type that is no collection
- **WHEN** a mark stands at an array, an `Optional`, a `Stream` or a bean
- **THEN** the mapper compiles as without the annotation

#### Scenario: Two arrays that are both marked
- **WHEN** a mapper declares `int @Unmodifiable [] m(int @Unmodifiable [] s)`
- **THEN** the target gets a copy of the array

#### Scenario: Two goals that differ only in a mark
- **WHEN** one target of a mapper has the properties `List<C> open` and `@Unmodifiable List<C> closed`, both from one `List<A>`
- **THEN** `open` can be changed and `closed` cannot be changed

#### Scenario: Different marks in two super-types
- **WHEN** two super-types of a mapper declare one method, and only one of them marks the result as unmodifiable
- **THEN** the compilation fails

#### Scenario: Different marks in two super-types of a used type
- **WHEN** a type in `uses` inherits one method from two interfaces, and only one of them has a mark
- **THEN** the mapper compiles, and the method is one candidate
