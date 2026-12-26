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
