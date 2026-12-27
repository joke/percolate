# Container Expansion Spec

## Purpose

This spec defines what percolate does with the content of a container: the copy, the elements and their nullness. The built-in containers are data for the built-in strategies (see `container-codegen-spi`), and `mapping-structure` decides which case applies to a source and a target. The engine invents no bridge between container paradigms.

## Requirements

### Requirement: No engine-invented cross-paradigm bridges

The engine SHALL NOT synthesise a conversion between container paradigms that no strategy declared. A
collection ↔ reactive bridge (e.g. a blocking `Flux → List` via `collectList().block()`) is produced
only if a strategy explicitly emits it; absent that, the goal is reported as without a solution. This keeps
reactive code from being silently given a blocking conversion.

#### Scenario: Reactive-to-collection is not auto-bridged
- **WHEN** a `List<B>` target has only a `Flux<A>` source and no strategy declares the bridge
- **THEN** no blocking conversion is generated and the goal has no solution

### Requirement: Element mapping keeps each element

An element mapping into a collection SHALL demand the target element with its declared nullness. A `null` result SHALL stay in a collection that permits `null` elements. A `NULLABLE` result for a non-null element SHALL be a compile error.

#### Scenario: The target permits null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of `List<@Nullable B>`
- **THEN** the list contains `null` for each `null` result

#### Scenario: The target has non-null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `List<B>`
- **THEN** the compilation fails

#### Scenario: A Flux of non-null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `Flux<B>` and the stream strategies are present
- **THEN** the compilation fails

#### Scenario: A mapper method that is a container mapping
- **WHEN** `List<@Nullable B> map(List<A>)` uses a `@Nullable` conversion from `A` to `B`
- **THEN** the generated code calls the conversion and does not call `map`

#### Scenario: The mapper has no null marking
- **WHEN** a `@Nullable` conversion result feeds the elements of `List<B>` and nothing marks the mapper
- **THEN** the compilation fails if `percolate.nullness.default` is not set
- **AND** the list contains `null` for each `null` result if the option is `nullable`

### Requirement: Presence mapping accepts a null result where the wrapper does

A presence mapping SHALL demand its target element as `NULLABLE` when the wrapper changes `null` to an empty value. In all other cases it SHALL demand a `NON_NULL` element.

#### Scenario: Optional becomes empty
- **WHEN** a `@Nullable` conversion result feeds the element of `Optional<B>` from `Optional<A>`
- **THEN** the generated code is `opt.map(a -> …)` without a guard, and a `null` result gives an empty `Optional`

#### Scenario: A single reactive value rejects null
- **WHEN** a presence mapping of `Mono<A>` to `Mono<B>` demands its target element
- **THEN** the element is demanded as `NON_NULL`

### Requirement: A null element stays null or is an error

If the element of a source is `NULLABLE`, the rules for a single value SHALL apply to it. For a `NULLABLE` target element, a `null` element SHALL give a `null` element, and the conversion SHALL NOT be called. For a `NON_NULL` target element, the processor SHALL report a compile error. A method that accepts `null` SHALL be called directly. No element SHALL disappear.

#### Scenario: Both elements are nullable
- **WHEN** a `List<@Nullable String>` feeds a `List<@Nullable Integer>` through `Integer conv(String s)`
- **THEN** a `null` element gives a `null` element, and `conv` is not called for it

#### Scenario: The target element is non-null
- **WHEN** a `List<@Nullable String>` feeds a `Set<String>`, or a `List<Integer>` through `Integer conv(String s)`
- **THEN** the compilation fails

#### Scenario: A method accepts null
- **WHEN** a `List<@Nullable String>` feeds a `List<Integer>` through `Integer conv(@Nullable String s)`
- **THEN** the generated code calls `conv` for each element, without a check

#### Scenario: An assembled element
- **WHEN** a `List<@Nullable Person>` feeds a `List<@Nullable PersonView>`, and the mapper has an abstract method from `Person` to `PersonView`
- **THEN** a `null` person gives a `null` view

### Requirement: A source container never becomes a target

If a source and a target have the same content, and the target is a `List`, `Set`, `Collection`, `Map` or an array, the generated code SHALL make a new container, also if the target is only a supertype of the container and SHALL keep the order of the source. It SHALL NOT assign the source, unless the source and the target are both marked as unmodifiable (see `collection-modifiability`). The elements SHALL be passed on.

#### Scenario: Each kind of container
- **WHEN** the source and the target have the same type `List<A>`, `Set<A>`, `Collection<A>`, `Map<K, V>` or `A[]`
- **THEN** the generated code is `new ArrayList<>(s)`, `new LinkedHashSet<>(s)`, `new ArrayList<>(s)`, `new LinkedHashMap<>(s)` or `s.clone()`

#### Scenario: A change of the source
- **WHEN** a caller adds an element to the source list after the mapping
- **THEN** the target does not contain this element

#### Scenario: A container in a bean
- **WHEN** a property `List<String>` feeds a constructor parameter, a builder method or a setter with the type `List<String>`
- **THEN** the target gets a copy

#### Scenario: A nullable container
- **WHEN** a mapper declares `@Nullable List<String> m(@Nullable List<String> s)`
- **THEN** a `null` source gives `null`, and each other source gives a copy

#### Scenario: An array of a primitive type and a wildcard
- **WHEN** a mapper declares `int[] m(int[] s)` or `List<? extends Number> m(List<? extends Number> s)`
- **THEN** the compilation succeeds, and the target gets a copy

#### Scenario: Nested containers
- **WHEN** a mapper declares `List<List<String>> m(List<List<String>> s)`
- **THEN** the outer list is new, and the inner lists are passed on

#### Scenario: A target that hides the container
- **WHEN** a mapper declares `Object m(List<String> s)`
- **THEN** the target is a copy of the list

#### Scenario: Both are unmodifiable
- **WHEN** a mapper declares `@Unmodifiable List<String> m(@Unmodifiable List<String> s)`
- **THEN** the generated code is `return s;`

### Requirement: A container with a different element nullness is mapped by element

If a container of non-null elements feeds a container of nullable elements, the generated code SHALL make a new container. It SHALL NOT contain a mapping that returns its own parameter.

#### Scenario: A list
- **WHEN** a mapper declares `List<@Nullable String> m(List<String> s)`
- **THEN** the generated code collects the elements of `s` into a new `ArrayList` and calls no conversion

#### Scenario: The result of a method
- **WHEN** `List<String> names(Person p)` is the only route to a `List<@Nullable String>`
- **THEN** the generated code copies the result of `names`

### Requirement: An element mapping into an array compiles

An element mapping into an array of objects SHALL make an array of the target type.

#### Scenario: A list to an array
- **WHEN** a mapper declares `String[] m(List<String> s)`
- **THEN** the generated code compiles, and gives a `String[]`

#### Scenario: An array with a conversion
- **WHEN** a `String[]` feeds an `Integer[]` through `Integer conv(String s)`
- **THEN** the generated code compiles, and gives an `Integer[]`

#### Scenario: An array of a generic type
- **WHEN** a `List<List<String>>` feeds a `List<String>[]`
- **THEN** the generated code compiles

### Requirement: An element of a subtype is used directly

If the element of a source is a subtype of the target element, the mapping SHALL use it without a conversion. The generated code SHALL compile also for nested containers. A container SHALL NOT become one element of a type that hides its elements, such as `Object`. A mapping that keeps the nesting SHALL win over a mapping that puts an inner container of a subtype into a new container.

#### Scenario: Nested lists
- **WHEN** a `List<List<Integer>>` feeds a `List<List<Number>>`
- **THEN** the generated code compiles, and the result contains the same numbers

#### Scenario: A list of objects
- **WHEN** a `List<String>` feeds a `List<Object>`
- **THEN** the result contains the same strings, and not one list

#### Scenario: Inner lists of a subtype
- **WHEN** a `List<List<ArrayList<String>>>` feeds a `List<List<List<String>>>`
- **THEN** the result has the same nesting, and each inner list is a copy

#### Scenario: An array of a subtype
- **WHEN** an `Integer[]` feeds a `Number[]`
- **THEN** the result is a new `Number[]`, and not a clone of the source

### Requirement: A value without a change of its container is passed on

Percolate SHALL NOT copy an `Optional`, a `Stream`, a `Mono`, a `Flux` or a type that it does not know as a container. It SHALL NOT copy the argument or the result of a method that the author wrote.

#### Scenario: An Optional
- **WHEN** a mapper declares `Optional<String> m(Optional<String> s)`
- **THEN** the generated code is `return s;`

#### Scenario: The argument of a method
- **WHEN** a `List<String>` feeds an `Integer` through `Integer size(List<String> s)`
- **THEN** the method gets the source itself

#### Scenario: The result of a method
- **WHEN** `List<String> names(Person p)` produces a target `List<String>`
- **THEN** the generated code uses the result directly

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
