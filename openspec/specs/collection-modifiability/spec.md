# collection-modifiability Specification

## Purpose

Defines which collections and maps of a generated mapper can be changed, how an author states it with an annotation, and when percolate copies, wraps or passes on a value.

## Requirements

### Requirement: A created collection can be changed by default

Each `List`, `Set`, `Collection` and `Map` that percolate creates for a target without a mark SHALL accept each change that its type permits. This SHALL NOT depend on the route: a copy, a mapping of the elements and one wrapped value SHALL have the same behaviour.

#### Scenario: One value for a list
- **WHEN** an `A` feeds a `List<C>`
- **THEN** the result has one element, and the caller can add a second one

#### Scenario: A mapping of the elements
- **WHEN** a `List<A>` feeds a `List<C>` or a `Set<C>`
- **THEN** the caller can add an element to the result

#### Scenario: An unmodifiable source
- **WHEN** a `List.of(1, 2)` feeds a `List<Integer>`
- **THEN** the caller can add an element to the result

### Requirement: A created set keeps the order of its source

A `Set` that percolate creates SHALL have the order of the elements of its source, also if the elements are converted.

#### Scenario: A set with a conversion
- **WHEN** a `Set<A>` with the elements 3, 1 and 2 in this order feeds a `Set<C>`
- **THEN** the result has the order C3, C1, C2

### Requirement: The name of an annotation is sufficient

Percolate SHALL recognise an annotation only by its simple name, in each package. `Unmodifiable`, `Unmutable`, `Immutable` and `UnmodifiableView` SHALL mark a type as unmodifiable. `Modifiable` and `Mutable` SHALL mark it as modifiable, which is equal to no mark. If annotations at one place contradict each other, they SHALL have no effect.

#### Scenario: An own annotation
- **WHEN** a target has the type `@Unmodifiable List<C>`, and the annotation is a class of the author
- **THEN** the result cannot be changed

#### Scenario: Each name
- **WHEN** a target is marked with one of the names for unmodifiable
- **THEN** each of them gives a result that cannot be changed

#### Scenario: A modifiable target
- **WHEN** a target is marked with `@Modifiable` or `@Mutable`
- **THEN** the generated code is the same as without the annotation

#### Scenario: A contradiction
- **WHEN** a target is marked with `@Modifiable` and `@Unmodifiable`
- **THEN** the mapper compiles, and the result can be changed

### Requirement: The mark is read where the type is declared

Percolate SHALL read a mark from the annotations of the type and from the annotations of the member that declares it: a method, a parameter or a field. An annotation of the member SHALL describe only the outermost type. A mark of a type argument SHALL describe this part.

#### Scenario: An annotation that cannot stand at a type
- **WHEN** the annotation `@Immutable` is permitted only at a method, and it stands at a mapper method that returns `List<C>`
- **THEN** the returned list cannot be changed

#### Scenario: A property
- **WHEN** a constructor parameter, a parameter of a setter or a parameter of a builder method is an `@Unmodifiable List<C>`
- **THEN** the target gets a list that cannot be changed

#### Scenario: A part of a type
- **WHEN** a `List<List<A>>` feeds a `List<@Unmodifiable List<C>>`
- **THEN** the outer list can be changed, and each inner list cannot be changed

### Requirement: An unmodifiable target gets an unmodifiable collection

For a target that is marked as unmodifiable, percolate SHALL give a `List`, `Set`, `Collection`, `Map`, `SequencedMap`, `SortedMap` or `NavigableMap` that refuses each change, and that has no connection to the source. It SHALL accept `null` where the target permits it.

#### Scenario: Equal content
- **WHEN** a `List<A>` feeds an `@Unmodifiable List<A>`, and the caller then changes the source
- **THEN** the result does not change, and it refuses a change

#### Scenario: Converted content
- **WHEN** a `List<A>` feeds an `@Unmodifiable List<C>`, or a `Map<String, A>` feeds an `@Unmodifiable Map<String, C>`
- **THEN** the content is converted, and the result refuses a change

#### Scenario: A null element
- **WHEN** a `List<@Nullable A>` with a `null` element feeds an `@Unmodifiable List<@Nullable C>`
- **THEN** the result contains `null`

#### Scenario: A nullable target
- **WHEN** a `@Nullable List<A>` feeds a `@Nullable @Unmodifiable List<C>`
- **THEN** `null` gives `null`, and each other list gives a list that refuses a change

#### Scenario: A sorted map
- **WHEN** a `Map<String, A>` feeds an `@Unmodifiable SortedMap<String, C>`
- **THEN** the result is sorted and refuses a change

### Requirement: An unmodifiable source is passed on

If source and target have the same type, the source is marked as unmodifiable and is no view, and the target is marked as unmodifiable, percolate SHALL pass on the source. In each other case of a `List`, `Set`, `Collection` or `Map` it SHALL make a copy. `UnmodifiableView` SHALL be a view.

#### Scenario: Both are unmodifiable
- **WHEN** an `@Unmodifiable List<A>` feeds an `@Immutable List<A>`
- **THEN** the target gets the object of the source

#### Scenario: The source is a view
- **WHEN** an `@UnmodifiableView List<A>` feeds an `@Unmodifiable List<A>`
- **THEN** the target gets a copy that refuses a change

#### Scenario: Only the source is unmodifiable
- **WHEN** an `@Unmodifiable List<A>` feeds a `List<A>`
- **THEN** the target gets a copy that can be changed

### Requirement: A sorted map with a mark is copied

A `SortedMap`, `NavigableMap` or `SequencedMap` SHALL be copied if the source or the target is marked as unmodifiable and the source is not passed on. If neither has such a mark, it SHALL be passed on to a target of its type. A copy of a sorted map for a map of the same type SHALL keep the comparator of the source.

#### Scenario: Only the source is an unmodifiable sorted map
- **WHEN** an `@Unmodifiable SortedMap<K, V>` with a comparator feeds a `SortedMap<K, V>`
- **THEN** the target gets a copy that can be changed and has the same comparator

#### Scenario: A sorted map without a mark
- **WHEN** a `SortedMap<K, V>` feeds a `SortedMap<K, V>`
- **THEN** the target gets the object of the source

#### Scenario: A wildcard as the key of a sorted map
- **WHEN** a `SortedMap<? extends String, A>` feeds an `@Unmodifiable SortedMap<? extends String, A>`
- **THEN** the generated code compiles, and the result refuses a change

### Requirement: A part with a different mark is mapped

If a source and a target are sequences or maps, and they differ only in the marks of their parts, percolate SHALL map each element or entry, so that each part follows its mark. If all marks of the parts are equal, the parts SHALL be passed on as before, except for a view. For a value that can be absent, percolate SHALL map the present value in the same way.

#### Scenario: Only the inner list of the target is unmodifiable
- **WHEN** a `List<List<A>>` feeds a `List<@Unmodifiable List<A>>`
- **THEN** each inner list is a copy that refuses a change

#### Scenario: Only the inner list of the source is unmodifiable
- **WHEN** a `List<@Unmodifiable List<A>>` feeds a `List<List<A>>`
- **THEN** each inner list is a copy that can be changed

#### Scenario: No marks
- **WHEN** a `List<List<A>>` feeds a `List<List<A>>`
- **THEN** the outer list is a copy, and the inner lists are passed on

#### Scenario: A part of a value that can be absent
- **WHEN** an `Optional<List<A>>` feeds an `Optional<@Unmodifiable List<A>>`, or a `@Nullable List<List<A>>` feeds a `@Nullable List<@Unmodifiable List<A>>`
- **THEN** each inner list refuses a change

### Requirement: A mark at some parts has no effect

A mark at a part that is an array, or a class without type arguments, SHALL have no effect on the generated code. A mark has no effect at a part that percolate cannot map on its own: a part of a `Collection`, of a type that is no sequence or map and can not be absent, or behind a wildcard of a sequence.

#### Scenario: A marked class as a part
- **WHEN** a `List<A>` feeds a `List<@Immutable A>`, or a `List<int[]>` feeds a `List<int @Unmodifiable []>`
- **THEN** the generated code is the same as without the mark

#### Scenario: A part that cannot be mapped
- **WHEN** a `Collection<List<A>>` feeds a `Collection<@Unmodifiable List<A>>`
- **THEN** the mapper compiles, and the inner lists are passed on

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

### Requirement: All declarations of a called method have the mark of a parameter

If a type inherits one method that percolate can call from two super-types, a mark for unmodifiable at a parameter SHALL count only if each of these declarations has a mark for unmodifiable at the same place. Otherwise the parameter SHALL have no mark there. This SHALL apply to each part of the type of the parameter. It SHALL NOT cause an error or a warning. The names of the super-types SHALL NOT decide what the method gets.

#### Scenario: A mark in one of two declarations
- **WHEN** a used type inherits `Box box(@Unmodifiable List<A> a)` and `Box box(List<A> a)` from two interfaces, and a `Set<A>` feeds `box` with `using`
- **THEN** the method can change the list that it gets, for both orders of the names of the interfaces

#### Scenario: A mark in both declarations
- **WHEN** one interface declares `Box box(@Unmodifiable List<A> a)`, the other one declares `Box box(@Immutable List<A> a)`, and a `Set<A>` feeds `box` with `using`
- **THEN** the method gets a list that refuses each change

#### Scenario: A mark at a part in one of two declarations
- **WHEN** a used type inherits `Box box(List<@Unmodifiable List<A>> a)` and `Box box(List<List<A>> a)`, and a `Set<List<A>>` feeds `box` with `using`
- **THEN** the method can change each inner list that it gets, for both orders of the names of the interfaces

#### Scenario: A method with several parameters
- **WHEN** a used type inherits a method with two parameters from two interfaces, only one of them marks the first parameter, and a mapping with `using` and without `source` converts the argument for it
- **THEN** the method can change the list that it gets, for both orders of the names of the interfaces

#### Scenario: A class and an interface
- **WHEN** a mapper extends a class with `Box box(@Unmodifiable List<A> a)` and implements an interface with `Box box(List<A> a)`, and a `Set<A>` feeds `box` with `using`
- **THEN** the method can change the list that it gets, for both orders of the names

#### Scenario: One declaration
- **WHEN** a used type has the one declaration `Box box(@Unmodifiable List<A> a)`, and a `Set<A>` feeds `box` with `using`
- **THEN** the method gets a list that refuses each change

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
