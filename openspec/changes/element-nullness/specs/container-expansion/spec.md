# Spec Delta

## ADDED Requirements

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

If a source and a target have the same content, and the target is a `List`, `Set`, `Collection`, `Map` or an array, the generated code SHALL make a new container and SHALL keep the order of the source. It SHALL NOT assign the source. The elements SHALL be passed on.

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
- **THEN** the compilation fails, because percolate does not assign the source and knows no copy for the target

### Requirement: Values that cannot change are passed on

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

#### Scenario: A method of the author replaces the copy
- **WHEN** the mapper has `default List<String> keep(List<String> s) { return s; }`, and a `List<String>` property feeds a `List<String>`
- **THEN** the generated code calls `keep`

### Requirement: A container with a different element nullness is mapped by element

If a container of non-null elements feeds a container of nullable elements, the generated code SHALL make a new container. It SHALL NOT contain a mapping that returns its own parameter.

#### Scenario: A list
- **WHEN** a mapper declares `List<@Nullable String> m(List<String> s)`
- **THEN** the generated code is `s.stream().collect(Collectors.toList())`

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

### Requirement: A flatten conversion refuses nullable inner containers

If the inner container of a source can be `null`, percolate SHALL NOT flatten it, and SHALL report a compile error if no other route exists.

#### Scenario: A nullable inner list
- **WHEN** a `List<@Nullable List<A>>` feeds a `List<A>`
- **THEN** the compilation fails

#### Scenario: Code without null marking
- **WHEN** a `List<List<A>>` without a mark feeds a `List<A>`
- **THEN** the compilation succeeds if `percolate.nullness.default` is not set, and fails if it is `nullable`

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

## MODIFIED Requirements

### Requirement: A container projects its own kind to its intermediate for cross-kind grounding

A container SHALL implement `SourceProjection` (design D8) to project an in-scope source of **its own
kind**, or of a subtype of it, to its declared intermediate, with the nullness of the element — a JVM-collection container projects `Cont<X> → Stream<X>`; a
reactive container projects `Flux<X> → Flux<X>`. This source-facing projection is what lets the engine
ground a type-variable element-map port against a cross-kind source without the engine naming any kind:
the projected intermediate is then produced target-driven by the same container's `iterate`. A
container SHALL project **only** its own kind and SHALL NOT project across paradigms (no
`Flux → Stream`), so cross-paradigm bridges stay un-invented (see "No engine-invented cross-paradigm
bridges").

#### Scenario: A list projects to a stream so a stream map grounds across the kind boundary
- **WHEN** `Optional<Set<Claw>>` is demanded from a `List<Paw>` source (cross-kind, mismatched nesting)
- **THEN** the list container's projection contributes `Stream<Paw>`, and the decomposed
  `wrap ← collect ← map ← iterate` pipeline grounds with every demand concrete

#### Scenario: A subtype of the container
- **WHEN** a `Set<B>` is demanded from an `ArrayList<@Nullable A>` source
- **THEN** the projection of the list container contributes `Stream<@Nullable A>`

### Requirement: One value becomes a stream in one step

A strategy SHALL offer `Stream.of(x)` for a value that fits a `NON_NULL` element, if the demand is a `Stream` of the type of the value. It SHALL offer `Stream.ofNullable(x)` for a value that can be `null` only if the declared source of the demand is `NULLABLE` and the demand is not for an element of a container. For an array it SHALL offer `Stream.ofNullable(x)` instead of `Stream.of(x)`, which makes a stream of the elements. A different value SHALL NOT disappear from a stream. If the element of the demand is `NULLABLE`, `Stream.of(x)` SHALL weigh more than for a `NON_NULL` element, so that a `null` value gives a `null` container if the target permits it. It SHALL weigh less than each route through a `List`, a `Set` or an `Optional`.

#### Scenario: A value that is never null
- **WHEN** a `NON_NULL` `String` source feeds a `Stream<String>` slot
- **THEN** the generated code is `Stream.of(s)`

#### Scenario: A value that can be null
- **WHEN** a `@Nullable String` source feeds a `Stream<String>` slot
- **THEN** the generated code is `Stream.ofNullable(s)`, and no `null` check that throws is generated

#### Scenario: A conversion with a nullable result
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `List<B>`, and the source is a `List<A>`
- **THEN** the compilation fails, and no `Stream.ofNullable` leaves out an element

#### Scenario: A nullable element
- **WHEN** a `List<@Nullable String>` feeds a `List<List<String>>`
- **THEN** the compilation fails, and a `null` element does not become an empty list

#### Scenario: A null value for a nullable list
- **WHEN** a mapper declares `@Nullable List<@Nullable String> m(@Nullable String s)`
- **THEN** a `null` value gives `null`, and the compilation reports no ambiguity

#### Scenario: A null value for a non-null list of nullable elements
- **WHEN** a mapper declares `List<@Nullable String> m(@Nullable String s)`
- **THEN** a `null` value gives a list with one `null` element
