# Container Expansion Spec

## Purpose

This spec defines container expansion: the one-class-per-container strategies (`Optional` / `List` / `Set` / `Array`) that compose container conversions through each container's **own author-declared intermediate** (JDK containers over `Stream<E>`; a reactive container over its own type — no privileged universal intermediate). Each container gives kind-local `iterate` / `collect` / `wrap` / `unwrap` rules for its own kind only, plus a same-kind presence mapping; an `Optional` is presence and has no `iterate`, so no conversion leaves out an empty element; a generic, kind-free stream strategy gives the `map` / `flatMap` rules over streams. Cross-kind and flatten conversions emerge from composing over shared intermediates — each container's `SourceProjection` views its own kind as its intermediate, and no rule knows two kinds. The engine invents no cross-paradigm bridge.

## Requirements

### Requirement: Wrappers map presence in their own kind

A presence wrapper SHALL give a same-kind `mapPresence` rule with a scoped premise
(`Optional<A> → Optional<B>`, child `A → B`) that preserves presence, distinct from the stream path
(a wrapper has no `collect` terminal). `Optional<A> → Optional<B>` SHALL render `opt.map(a -> …)`, not
a stream round-trip.

#### Scenario: Optional maps presence directly
- **WHEN** `Optional<A> → Optional<B>` is produced
- **THEN** the plan contains a `mapPresence` rule rendering `opt.map(a -> …)`, with
  no `iterate`/`collect`

### Requirement: No engine-invented cross-paradigm bridges

The engine SHALL NOT synthesise a conversion between container paradigms that no strategy declared. A
collection ↔ reactive bridge (e.g. a blocking `Flux → List` via `collectList().block()`) is produced
only if a strategy explicitly emits it; absent that, the goal is reported as without a solution. This keeps
reactive code from being silently given a blocking conversion.

#### Scenario: Reactive-to-collection is not auto-bridged
- **WHEN** a `List<B>` target has only a `Flux<A>` source and no strategy declares the bridge
- **THEN** no blocking conversion is generated and the goal has no solution

### Requirement: A sequence container uses the intermediate that its author declares

A sequence container SHALL give an `iterate` rule to its own intermediate type and a `collect` rule from it, for its own kind only. JVM collections use `Stream<E>`, a reactive container uses its own reactive type. No intermediate SHALL be privileged. A presence wrapper SHALL NOT emit `collect`. An `Optional` SHALL also not emit `iterate`, because an empty `Optional` in a list would disappear without an error. A `Mono` SHALL emit `iterate`, because an empty `Mono` in a `Flux` is the usual behaviour of a reactive stream.

#### Scenario: A list iterates and a set collects through Stream
- **WHEN** a `Stream<E>` is the goal for a `List<E>` source, and a `Set<E>` from a `Stream<E>` source
- **THEN** the `List` container gives `iterate` and the `Set` container gives `collect`, each without knowledge of the other kind

#### Scenario: A reactive container uses its own intermediate
- **WHEN** a third-party `Flux` container is declared
- **THEN** it iterates and collects through its own reactive intermediate, with no engine change

#### Scenario: An Optional is not a sequence
- **WHEN** a `List<T>` is the goal for an `Optional<T>` source and no conversion method exists
- **THEN** the compilation fails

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

### Requirement: A conversion of an element stays in the container of the source

If a conversion can run in the container of the source or after the change to a stream, with the same number of steps, it SHALL run in the container of the source. If `map` and `flatMap` need the same number of steps, `map` SHALL win, so that the structure of the source stays.

#### Scenario: A conversion runs inside an Optional
- **WHEN** an `Optional<UUID>` source feeds a `@Nullable String` slot, and a conversion from `UUID` to `String` exists
- **THEN** the generated code converts with `Optional.map` before it calls `orElse(null)`

#### Scenario: Nested containers keep their structure
- **WHEN** a `List<List<UUID>>` source feeds a `List<List<String>>` slot
- **THEN** the generated code contains no `flatMap`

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

### Requirement: Cross-kind and flatten conversions emerge from single-kind rules

Percolate SHALL produce cross-kind conversions (`List` to `Set`) and flatten conversions (`List<List<A>>` to `List<B>`) from single-kind rules over a shared intermediate, with no dedicated rule. No container and no engine component SHALL contain logic for more than one kind. A conversion SHALL NOT leave out an element.

#### Scenario: Mismatched nesting composes from single-kind rules
- **WHEN** `List<List<A>>` to `Optional<Set<B>>` is the goal with the outer `List` as the only source
- **THEN** each rule of the plan is single-kind or kind-free, and the result contains each element

#### Scenario: A list of Optional values is not flattened
- **WHEN** a `List<Optional<A>>` feeds a `List<A>` with non-null elements
- **THEN** the compilation fails, because an empty element would disappear without an error

#### Scenario: A list of Optional values without null marking
- **WHEN** a `List<Optional<A>>` feeds a `List<A>` and nothing marks the mapper
- **THEN** the compilation fails if `percolate.nullness.default` is not set
- **AND** the list contains `null` for each empty element if the option is `nullable`

#### Scenario: An Optional feeds an empty reactive value
- **WHEN** an `Optional<A>` feeds a `Mono<B>` and a conversion from `A` to `B` exists
- **THEN** an empty `Optional` gives an empty `Mono`, and the generated code never gives a `null` `Mono`

### Requirement: Wrap and unwrap are total rules without a lambda

Wrapping and unwrapping SHALL be total rules with one premise and no scoped premise. `unwrap` of an `Optional` SHALL render `orElse(null)` and SHALL have a `NULLABLE` result. The generated code SHALL NOT contain `orElseThrow`.

#### Scenario: Wrap has no lambda
- **WHEN** `T` to `Optional<T>` is produced by wrapping
- **THEN** the rule has no scoped premise and is total

#### Scenario: Unwrap to a nullable or unmarked target
- **WHEN** an `Optional<T>` feeds a `@Nullable T`, or a `T` without null marking and `percolate.nullness.default` is `nullable`
- **THEN** an empty `Optional` gives `null`

#### Scenario: Unwrap to a non-null target
- **WHEN** an `Optional<T>` feeds a non-null `T`, or a `T` without null marking and `percolate.nullness.default` is not set, and the binding has no default
- **THEN** the compilation fails

### Requirement: A container projects its own kind to its intermediate

A container SHALL implement `SourceProjection` to project a source of **its own
kind**, or of a subtype of it, to its declared intermediate, with the nullness of the element — a JVM-collection container projects `Cont<X> → Stream<X>`; a
reactive container projects `Flux<X> → Flux<X>`. With this projection the stream strategy
maps the elements of a cross-kind source without the engine naming any kind:
the intermediate is then made by the `iterate` rule of the same container. A
container SHALL project **only** its own kind and SHALL NOT project across paradigms (no
`Flux → Stream`), so cross-paradigm bridges stay un-invented (see "No engine-invented cross-paradigm
bridges").

#### Scenario: A list projects to a stream so a stream map crosses the kind boundary
- **WHEN** `Optional<Set<Claw>>` is the goal for a `List<Paw>` source (cross-kind, mismatched nesting)
- **THEN** the list container's projection contributes `Stream<Paw>`, and the decomposed
  `wrap ← collect ← map ← iterate` pipeline has concrete goals only

#### Scenario: A subtype of the container
- **WHEN** a `Set<B>` is the goal for an `ArrayList<@Nullable A>` source
- **THEN** the projection of the list container contributes `Stream<@Nullable A>`
