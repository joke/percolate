# Spec Delta

## MODIFIED Requirements

### Requirement: Non-blocking downward interop bridges (sync to async)

The `reactor` module SHALL provide downward bridges that enter the reactive world without blocking a thread: `Optional<T> → Mono<T>` (`Mono.justOrEmpty`), `Stream<T> → Flux<T>` (`Flux.fromStream`, which the JDK collection containers feed via the shared `Stream` intermediate), and `T → Mono<T>` (`Mono.just`, the `Mono` container's `wrap`). These are target-driven conversions keyed on the concrete demanded reactive target.

`T → Flux<T>` SHALL render `Flux.just(x)`, or `Mono.justOrEmpty(x).flux()` for a `NULLABLE` source, so that the `Flux` permits more than one subscription.

`Mono.justOrEmpty` SHALL be offered only if the declared source of the demand can be absent: an `Optional`, or a `NULLABLE` value. An `Optional` SHALL become a `Mono` only if the author declared this `Mono`, and not as an intermediate value of a `Flux`. For a source that is always present, a conversion with a nullable result SHALL NOT become an empty `Mono`, because an element of a `Flux` would disappear without an error.

#### Scenario: Optional field to Mono field

- **WHEN** an `Optional<DTO>` field is mapped to a `Mono<DAO>` field and a `DTO → DAO` producer is resolvable
- **THEN** the generated code bridges via `Mono.justOrEmpty(...)` over the mapped optional

#### Scenario: List field to Flux field

- **WHEN** a `List<DTO>` field is mapped to a `Flux<DAO>` field and a `DTO → DAO` producer is resolvable
- **THEN** the generated code bridges via `Flux.fromStream(...)` over the mapped element stream

#### Scenario: Nullable field to Mono field

- **WHEN** a `@Nullable DTO` field is mapped to a `Mono<DAO>` field and a `DTO → DAO` producer is resolvable
- **THEN** an absent value gives an empty `Mono`, and the conversion is not called

#### Scenario: A nullable conversion result is not an empty Mono

- **WHEN** a `@Nullable` conversion result feeds a `Mono<B>`, or the elements of a `Flux<B>`, and the source is always present
- **THEN** the compilation fails, and the error names the conversion

#### Scenario: Nullable field to Flux field

- **WHEN** a `@Nullable String` field is mapped to a `Flux<String>` field
- **THEN** the generated code is `Mono.justOrEmpty(s).flux()`

#### Scenario: An empty Optional does not disappear from a Flux

- **WHEN** a `Flux<Optional<T>>` or an `Optional<T>` is mapped to a `Flux<T>`
- **THEN** the compilation fails

#### Scenario: A declared Mono element

- **WHEN** a `Flux<Optional<T>>` is mapped to a `Flux<Mono<T>>`
- **THEN** each empty `Optional` becomes an empty `Mono`

## ADDED Requirements

### Requirement: A Flux never contains null

The `reactor` module SHALL NOT bridge a `Stream` into a `Flux` with `@Nullable` elements, because Reactor throws for a `null` element. If the method has no other plan, the error SHALL state that a `Flux` cannot contain `null`.

#### Scenario: A nullable conversion result

- **WHEN** a mapper declares `Flux<@Nullable B> map(Flux<A>)`, and the conversion from `A` to `B` has a `@Nullable` result
- **THEN** the compilation fails

#### Scenario: A non-null conversion result

- **WHEN** a mapper declares `Flux<@Nullable B> map(Flux<A>)`, and the conversion from `A` to `B` has a non-null result
- **THEN** the compilation succeeds
