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

### Requirement: A container projects its own kind to its intermediate for cross-kind grounding
**Reason**: A sequence states how it is opened.
**Migration**: See `container-codegen-spi`.

### Requirement: Cross-kind and flatten conversions emerge from single-kind Operations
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
