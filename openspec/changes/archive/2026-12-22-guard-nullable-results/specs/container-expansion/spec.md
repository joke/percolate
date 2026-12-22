# Spec Delta

## ADDED Requirements

### Requirement: Element mapping honours the nullness of the target element

An element mapping into a collection SHALL demand the target element with its declared nullness. A `null` result SHALL stay in a collection that permits `null` elements. A collection of non-null elements SHALL NOT contain a `null` result.

#### Scenario: The target permits null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of `List<@Nullable B>`
- **THEN** the list contains `null` for each `null` result

#### Scenario: The target has non-null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `List<B>`
- **THEN** the list leaves out each `null` result

#### Scenario: A Flux leaves out null results
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `Flux<B>` and the stream strategies are present
- **THEN** the `Flux` leaves out each `null` result

#### Scenario: A mapper method that is a container mapping
- **WHEN** `List<B> map(List<A>)` uses a `@Nullable` conversion from `A` to `B`
- **THEN** the generated code calls the conversion and does not call `map`

#### Scenario: The mapper has no null marking
- **WHEN** a `@Nullable` conversion result feeds the elements of `List<B>` and nothing marks the mapper
- **THEN** the generated code maps the elements without a guard and without a filter

### Requirement: Presence mapping accepts a null result where the wrapper does

A presence mapping SHALL demand its target element as `NULLABLE` when the wrapper changes `null` to an empty value. In all other cases it SHALL demand a `NON_NULL` element.

#### Scenario: Optional becomes empty
- **WHEN** a `@Nullable` conversion result feeds the element of `Optional<B>` from `Optional<A>`
- **THEN** the generated code is `opt.map(a -> …)` without a guard, and a `null` result gives an empty `Optional`

#### Scenario: A single reactive value rejects null
- **WHEN** a presence mapping of `Mono<A>` to `Mono<B>` demands its target element
- **THEN** the element is demanded as `NON_NULL`
