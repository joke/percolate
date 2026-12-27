# Spec Delta

## ADDED Requirements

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
