# Spec Delta

## ADDED Requirements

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
