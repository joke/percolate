# Reactor Containers Spec

## Purpose

This spec defines the Project Reactor support: a third-party `percolate-spi` plugin (the `reactor` module) that declares `Flux` as a sequence and `Mono` as a presence type, and collects a `Flux` into a `Mono` of a sequence without a blocking call. Only the opt-in `reactor-blocking` module blocks. The engine names no reactive type.

## Requirements

### Requirement: Container mappings use the bean-field convention

Reactive container conversions SHALL generate in both shapes: as a **bean field** of reactive type
(sourced from another bean field via `@Map`, with the per-element transform delegated to a declared
`@Map`-annotated method), and as a **direct container-return** top-level method. The direct
container-return case (`Flux<DAO> map(Flux<DTO>)`, and the builtin `List<DAO> map(Set<DTO>)`) SHALL be supported and MUST behave identically across the JDK and reactive paradigms.

#### Scenario: Reactive field conversion composes

- **WHEN** a mapper maps a target bean field of type `Flux<DAO>` from a source bean field of type `Flux<DTO>` via `@Map(target="people", source="src.people")`, with a declared element method `DAO mapOne(DTO)`
- **THEN** the generated code produces the field via `src.getPeople().map(e -> mapOne(e))` and compiles

#### Scenario: Direct container-return generates the real plan

- **WHEN** a mapper declares a direct container-return method `Flux<DAO> map(Flux<DTO>)` with a declared element method `DAO mapOne(DTO)` (and identically for the builtin `List<DAO> mapAddresses(Set<DTO>)` with `DAO mapAddress(DTO)`)
- **THEN** the generated code delegates per element to the sibling method (`flux.map(e -> mapOne(e))`; `src.stream().map(e -> mapAddress(e)).collect(...)`) — never a `return this.map(src)` self-call and never a "no plan" diagnostic

### Requirement: Boundary-direction rule — upward crossings are never auto-invented

With only the `reactor` module on the annotation-processor classpath, the engine SHALL NOT auto-generate any async-to-sync (blocking) crossing of the JDK/reactive paradigm boundary. A demand that requires extracting a synchronous value from a reactive source SHALL be a compile error, never silently satisfied with `.block()`, `collectList().block()`, or `toStream()`.

#### Scenario: Mono field to scalar field reports no producer (negative)

- **WHEN** a `Mono<DTO>` field is mapped to a plain `DAO` field and only the `reactor` module is present
- **THEN** the compilation fails, and the generated output contains no `.block()`

#### Scenario: Flux field to synchronous collection field reports no producer (negative)

- **WHEN** a `Flux<DTO>` field is mapped to a `List<DAO>` field and only the `reactor` module is present
- **THEN** the compilation fails, and the generated output contains no `collectList().block()` or `toStream()`

### Requirement: A Flux never contains null

The `reactor` module SHALL NOT bridge a `Stream` into a `Flux` with `@Nullable` elements, because Reactor throws for a `null` element. If the method has no other plan, the error SHALL state that a `Flux` cannot contain `null`.

#### Scenario: A nullable conversion result

- **WHEN** a mapper declares `Flux<@Nullable B> map(Flux<A>)`, and the conversion from `A` to `B` has a `@Nullable` result
- **THEN** the compilation fails

#### Scenario: A non-null conversion result

- **WHEN** a mapper declares `Flux<@Nullable B> map(Flux<A>)`, and the conversion from `A` to `B` has a non-null result
- **THEN** the compilation succeeds

### Requirement: The content of a reactive type is never null

The `reactor` module SHALL declare that the content of a `Flux` and of a `Mono` is never `null`. `percolate.nullness.default` SHALL NOT change this. A value that can be `null` SHALL NOT become an element of a `Flux`.

#### Scenario: A Flux without null marking
- **WHEN** a mapper without a mark declares `Flux<String> m(Flux<Integer> s)`, a built-in or null-marked conversion exists, and `percolate.nullness.default` is `nullable`
- **THEN** the compilation succeeds

#### Scenario: A list with nullable elements
- **WHEN** a `List<@Nullable String>` feeds a `Flux<String>`
- **THEN** the compilation fails

#### Scenario: A list without null marking
- **WHEN** a mapper without a mark declares `Flux<String> m(List<String> s)`
- **THEN** the compilation succeeds if `percolate.nullness.default` is not set, and fails if it is `nullable`

### Requirement: A Flux is collected and not reduced

The `reactor` module SHALL map a `Flux<A>` to a `Mono` of a `List`, `Set` or array by element, without a blocking call, if the elements of the target are not `@Nullable`. It SHALL map a `Mono<T>` to a `Mono<Optional<T>>` with `singleOptional`. It SHALL NOT map a `Flux<T>` to a `Mono<T>` or to one value.

#### Scenario: A Flux for a Mono of a list
- **WHEN** a `Flux<A>` feeds a `Mono<List<C>>`
- **THEN** the generated code uses `collectList` and does not block, also with `reactor-blocking` on the processor path

#### Scenario: A Flux for a Mono of a list with nullable elements
- **WHEN** a `Flux<A>` feeds a `Mono<List<@Nullable C>>`, and only the `reactor` module is on the processor path
- **THEN** the compilation fails, because a `Flux` cannot contain `null`

#### Scenario: A Flux for a Mono of a set
- **WHEN** a `Flux<A>` feeds a `Mono<Set<C>>`
- **THEN** the generated code collects without a blocking call

#### Scenario: A Flux for one value
- **WHEN** a `Flux<A>` feeds a `Mono<C>`
- **THEN** the compilation fails, and the error names the signature of a possible method

### Requirement: Flux is a sequence and Mono is a presence type

The `reactor` module SHALL declare `Flux` as a sequence and `Mono` as a presence type, and SHALL use only the public SPI. Each case of `mapping-structure` SHALL apply to them without an exception. With only the `reactor` module, a mapping of a `Flux` or a `Mono` SHALL NOT use a `Stream` between two reactive types.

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

### Requirement: A Flux from a collection can be subscribed again

A `Flux` that percolate creates from a collection or an array SHALL give the same elements for each subscription. The elements SHALL be converted for each subscription, and nothing SHALL be subscribed when the mapper method builds the `Flux`.

#### Scenario: Two subscriptions
- **WHEN** a mapper maps a `List<A>`, a `Set<A>` or an `A[]` to a `Flux<C>`, and a caller subscribes two times
- **THEN** both subscribers get all elements

#### Scenario: A stream
- **WHEN** the source is a `Stream<A>`
- **THEN** the `Flux` can be subscribed one time, and the manual states this

#### Scenario: A third-party sequence
- **WHEN** a sequence of a third-party module that is not a `java.util.Collection` feeds a `Flux`
- **THEN** the source is opened with the operation of its sequence

### Requirement: The result of a blocking call can be absent

With `reactor-blocking`, percolate SHALL treat a `Mono<T>` that feeds a value as a source that can be absent.

#### Scenario: A non-null target
- **WHEN** a `Mono<String>` feeds a `String` that is not `@Nullable`, and the binding has no default
- **THEN** the compilation fails, as for an `Optional<String>`

#### Scenario: A default
- **WHEN** the same binding declares `defaultValue = "x"`
- **THEN** an empty `Mono` gives `"x"`

#### Scenario: A nullable target
- **WHEN** the target is `@Nullable`
- **THEN** an empty `Mono` gives `null`

#### Scenario: An Optional in a Mono
- **WHEN** a `Mono<Optional<A>>` feeds an `Optional<C>`
- **THEN** an empty `Mono` and an empty `Optional` give an empty `Optional`

### Requirement: An Optional of a Mono feeds a Mono

The `reactor` module SHALL map an `Optional<Mono<A>>` to a `Mono<C>` without a blocking call, and the generated code SHALL compile.

#### Scenario: A present Mono
- **WHEN** an `Optional<Mono<A>>` feeds a `Mono<C>`
- **THEN** the result gives the converted value, and it is empty if the `Optional` or the `Mono` is empty

### Requirement: The modules do not need Reactor on the processor path

The `reactor` and `reactor-blocking` modules SHALL work if reactor-core is only on the compile class path of the consumer.

#### Scenario: The documented setup
- **WHEN** a consumer adds only the `reactor` module to the annotation processor path
- **THEN** a mapper from `List<String>` to `Flux<String>` compiles

### Requirement: A reactive target can block with reactor-blocking

With `reactor-blocking`, a `Mono` or `Flux` target that no operator of Reactor gives SHALL be made from a value, and the mapper method then blocks when it is called. The manual SHALL warn about this. Without the module, such a mapping SHALL be a compile error. A mapping of a `Flux<A>` to a `Flux<C>`, of a `Mono<A>` to a `Mono<C>`, and of a `Flux<A>` to a `Mono` of a sequence with elements that are not `@Nullable` SHALL NOT block when the mapper method is called, also not with the module.

#### Scenario: A Mono that wraps a value
- **WHEN** a mapper with `reactor-blocking` maps a `Flux<A>` to a `Mono<Optional<List<C>>>`, or a `List<Mono<A>>` to a `Mono<List<@Nullable C>>`
- **THEN** the mapper method blocks when it is called

#### Scenario: A nullable Flux from a Mono
- **WHEN** a mapper with `reactor-blocking` maps a `Mono<A>` to a `@Nullable Flux<C>`
- **THEN** the mapper method blocks when it is called

#### Scenario: A direct pair with the module
- **WHEN** a mapper with `reactor-blocking` maps a property of the type `Flux<A>` to a property of the type `Mono<List<C>>`
- **THEN** the mapper method subscribes nothing and does not block

### Requirement: A Mono keeps an Optional content of another presence type

If a `Mono` takes the value of a presence type that cannot be given as an `Optional`, the content SHALL stay as it is, also if it is an `Optional`.

#### Scenario: Optional content
- **WHEN** a `Box<Optional<String>>` of a third party feeds a `Mono<Optional<String>>`
- **THEN** the generated code compiles, and the `Mono` emits the `Optional`

### Requirement: A collected sequence follows its mark

If a `Flux` is collected into a `List` or a `Set`, inside of a `Mono` or with a blocking call, the result SHALL follow the rules of `collection-modifiability`. A blocking call SHALL NOT be added for this.

#### Scenario: An unmodifiable list in a Mono
- **WHEN** a `Flux<A>` feeds a `Mono<@Unmodifiable List<C>>`
- **THEN** the list refuses a change, and the generated code does not block

#### Scenario: A list without a mark
- **WHEN** a `Flux<A>` feeds a `Mono<List<A>>`
- **THEN** the list can be changed

#### Scenario: A blocking call
- **WHEN** a `Flux<A>` feeds an `@Unmodifiable List<A>`, and the module for blocking calls is present
- **THEN** the list refuses a change
