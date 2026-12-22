# Spec Delta

## ADDED Requirements

### Requirement: An endless cycle between mapper methods is an error

The processor SHALL report an error when the winning plans of generated mapper methods call each other in a cycle and no call in the cycle reads a part of its source through an accessor. The error SHALL name the methods in the cycle and SHALL be positioned at the mapper type. A mapper with such an error SHALL NOT be generated.

#### Scenario: Two container methods call each other
- **WHEN** a mapper declares `Flux<B> f(Flux<A>)` and `Mono<B> m(Mono<A>)` and has no conversion from `A` to `B`
- **THEN** the compilation fails with one error that names `f` and `m`

#### Scenario: Recursion over children is valid
- **WHEN** `List<V> all(List<N>)` calls `V map(N)` for each element, and `map` calls `all` with the children of its parameter
- **THEN** no cycle error is reported
