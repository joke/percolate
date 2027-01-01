# Spec Delta

## MODIFIED Requirements

### Requirement: Nullability has two states

The `percolate-spi` module SHALL define an enum `io.github.joke.percolate.spi.type.Nullability` with exactly two values, in this declaration order:

- `NULLABLE` — the value may be null.
- `NON_NULL` — the value is never null.

No value SHALL stand for an unspecified nullness. `Nullability` SHALL reside in the package `io.github.joke.percolate.spi.type`, which is `@NullMarked`.

#### Scenario: Nullability has exactly two values in declaration order
- **WHEN** `Nullability.values()` is invoked
- **THEN** the result contains exactly `NULLABLE`, `NON_NULL` in that order
