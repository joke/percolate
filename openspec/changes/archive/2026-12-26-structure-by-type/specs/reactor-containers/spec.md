# Spec Delta

## ADDED Requirements

### Requirement: A Flux is collected and not reduced

The `reactor` module SHALL map a `Flux<A>` to a `Mono` of a `List`, `Set` or array by element, without a blocking call. It SHALL map a `Mono<T>` to a `Mono<Optional<T>>` with `singleOptional`. It SHALL NOT map a `Flux<T>` to a `Mono<T>` or to one value.

#### Scenario: A Flux for a Mono of a list
- **WHEN** a `Flux<A>` feeds a `Mono<List<C>>`
- **THEN** the generated code uses `collectList` and does not block, also with `reactor-blocking` on the processor path

#### Scenario: A Flux for a Mono of a set
- **WHEN** a `Flux<A>` feeds a `Mono<Set<C>>`
- **THEN** the generated code collects without a blocking call

#### Scenario: A Flux for one value
- **WHEN** a `Flux<A>` feeds a `Mono<C>`
- **THEN** the compilation fails, and the error names the signature of a possible method

### Requirement: Flux is a sequence and Mono is a presence type

The `reactor` module SHALL declare `Flux` as a sequence and `Mono` as a presence type, and SHALL use only the public SPI. Each case of `mapping-structure` SHALL apply to them without an exception. A mapping of a `Flux` or a `Mono` SHALL NOT use a `Stream` between two reactive types.

#### Scenario: Two Flux types
- **WHEN** a `Flux<A>` feeds a `Flux<C>`
- **THEN** the generated code uses `map` of the `Flux` and no `Stream`

#### Scenario: Two Mono types
- **WHEN** a `Mono<A>` feeds a `Mono<C>`
- **THEN** the generated code uses `map` of the `Mono`

#### Scenario: A Mono for a Flux
- **WHEN** a `Mono<A>` feeds a `Flux<C>`
- **THEN** the compilation fails, as for an `Optional<A>` and a `List<C>`

### Requirement: A value enters a reactive type without a blocking call

The `reactor` module SHALL map a sequence to a `Flux` by element, and a value to a `Mono`. A source that can be absent SHALL give an empty `Mono`. A conversion with a nullable result SHALL NOT give an empty `Mono` if the source is always present.

#### Scenario: A list for a Flux
- **WHEN** a `List<A>` feeds a `Flux<C>`
- **THEN** the `Flux` gives each converted element in the order of the list

#### Scenario: An Optional for a Mono
- **WHEN** an `Optional<A>` feeds a `Mono<C>`
- **THEN** an empty `Optional` gives an empty `Mono`, and the conversion is not called

#### Scenario: A nullable value for a Mono
- **WHEN** a `@Nullable A` feeds a `Mono<C>`
- **THEN** `null` gives an empty `Mono`, and the conversion is not called

#### Scenario: A nullable result
- **WHEN** a `@Nullable` conversion result feeds a `Mono<C>` or the elements of a `Flux<C>`, and the source is always present
- **THEN** the compilation fails, and the error names the conversion

#### Scenario: An empty Optional in a Flux
- **WHEN** a `Flux<Optional<A>>` feeds a `Flux<Mono<A>>`
- **THEN** each empty `Optional` gives an empty `Mono`

### Requirement: An additional module permits blocking calls

Only the `reactor-blocking` module SHALL map a `Flux` to a sequence of the JDK, and a `Mono` to a value or an `Optional`. A route without a blocking call SHALL win, if it exists. The module SHALL NOT map a `Flux` to one value.

#### Scenario: A Flux for a list
- **WHEN** a `Flux<A>` feeds a `List<C>`, and `reactor-blocking` is on the processor path
- **THEN** each element is converted, and the compilation fails without this module

#### Scenario: A Mono for an Optional
- **WHEN** a `Mono<A>` feeds an `Optional<C>`, and the module is on the processor path
- **THEN** an empty `Mono` gives an empty `Optional`

#### Scenario: Two Mono types
- **WHEN** a `Mono<A>` feeds a `Mono<C>`, and the module is on the processor path
- **THEN** the generated code contains no blocking call

## REMOVED Requirements

### Requirement: Same-paradigm reductions stay reactive
**Reason**: `single()` fails at run time for zero or two elements, and a sequence never becomes one value.
**Migration**: See "A Flux is collected and not reduced". Write a method with `single()`, `next()` or `last()`.


### Requirement: Reactor container family over a single shared Flux intermediate
**Reason**: A container states its kind, and an empty `Mono` does not become an empty `Flux`.
**Migration**: See "Flux is a sequence and Mono is a presence type". Write a method with `mono.flux()`.

### Requirement: Flux is its own intermediate
**Reason**: There is no projection that could form a loop.
**Migration**: See "Flux is a sequence and Mono is a presence type".

### Requirement: Non-blocking downward interop bridges (sync to async)
**Reason**: A `null` value is refused for a non-null `Flux`.
**Migration**: See "A value enters a reactive type without a blocking call".

### Requirement: The opt-in blocking module provides the upward crossings
**Reason**: `SourceProjection` does not exist, and a `Flux` is not reduced to one value.
**Migration**: See "An additional module permits blocking calls".

## MODIFIED Requirements

### Requirement: Boundary-direction rule — upward crossings are never auto-invented

With only the `reactor` module on the annotation-processor classpath, the engine SHALL NOT auto-generate any async-to-sync (blocking) crossing of the JDK/reactive paradigm boundary. A demand that requires extracting a synchronous value from a reactive source SHALL be a compile error, never silently satisfied with `.block()`, `collectList().block()`, or `toStream()`.

#### Scenario: Mono field to scalar field reports no producer (negative)

- **WHEN** a `Mono<DTO>` field is mapped to a plain `DAO` field and only the `reactor` module is present
- **THEN** the compilation fails, and the generated output contains no `.block()`

#### Scenario: Flux field to synchronous collection field reports no producer (negative)

- **WHEN** a `Flux<DTO>` field is mapped to a `List<DAO>` field and only the `reactor` module is present
- **THEN** the compilation fails, and the generated output contains no `collectList().block()` or `toStream()`
