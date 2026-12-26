# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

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
