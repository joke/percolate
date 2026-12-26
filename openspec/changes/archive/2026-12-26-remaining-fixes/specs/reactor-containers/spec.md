# Spec Delta

## ADDED Requirements

### Requirement: A Mono keeps an Optional content of another presence type

If a `Mono` takes the value of a presence type that cannot be given as an `Optional`, the content SHALL stay as it is, also if it is an `Optional`.

#### Scenario: Optional content
- **WHEN** a `Box<Optional<String>>` of a third party feeds a `Mono<Optional<String>>`
- **THEN** the generated code compiles, and the `Mono` emits the `Optional`
