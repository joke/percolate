# Spec Delta

## ADDED Requirements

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

## REMOVED Requirements

### Requirement: Values that cannot change are passed on
**Reason**: A method for equal types is not called automatically.
**Migration**: See "A value without a change of its container is passed on". Name the method with `using`.

### Requirement: A container projects its own kind to its intermediate
**Reason**: A sequence states how it is opened.
**Migration**: See `container-codegen-spi`.

### Requirement: Cross-kind and flatten conversions emerge from single-kind rules
**Reason**: `mapping-structure` decides the structure without a cost. Percolate does not flatten.
**Migration**: Write a method, for example `default Set<String> all(List<List<String>> s) { return s.stream().flatMap(List::stream).collect(toSet()); }`.

### Requirement: One value becomes a stream in one step
**Reason**: `mapping-structure` decides the structure without a cost. A `null` value is refused for a non-null sequence.
**Migration**: Make the target `@Nullable`, declare a default, or write a method.

### Requirement: A conversion of an element stays in the container of the source
**Reason**: `mapping-structure` decides the structure without a cost.
**Migration**: See `mapping-structure`, "A sequence is mapped element by element".

### Requirement: A flatten conversion refuses nullable inner containers
**Reason**: Percolate does not flatten.
**Migration**: None.

### Requirement: Wrappers map presence in their own kind
**Reason**: An absent value is one case for each presence type and for `@Nullable`.
**Migration**: See `mapping-structure`, "Absence is decided before the value".

### Requirement: A sequence container uses the intermediate that its author declares
**Reason**: A container states its kind, and it gives no rules of its own.
**Migration**: See `container-codegen-spi`, "A container is a sequence or a presence type".

### Requirement: Wrap and unwrap are total rules without a lambda
**Reason**: Wrapping and reading a value are cases of the structure, not rules of one container.
**Migration**: See `mapping-structure`. The generated code never throws for an absent value.


## MODIFIED Requirements

### Requirement: A source container never becomes a target

If a source and a target have the same content, and the target is a `List`, `Set`, `Collection`, `Map` or an array, the generated code SHALL make a new container, also if the target is only a supertype of the container and SHALL keep the order of the source. It SHALL NOT assign the source. The elements SHALL be passed on.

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
