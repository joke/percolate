# Spec Delta

## MODIFIED Requirements

### Requirement: The content of some types is never null

The type argument of a presence type, and of a sequence that does not accept `null` elements, SHALL be `NON_NULL` if no annotation says something different. This follows from the container, without a further declaration. It applies to `Optional`, `Mono` and `Flux`. The processor SHALL contain no name of such a type.

#### Scenario: Code without null marking
- **WHEN** a mapper without a mark declares `Optional<String>`, and `percolate.nullness.default` is `nullable`
- **THEN** the `Optional` is nullable, and its content is not

#### Scenario: An explicit annotation
- **WHEN** a mapper declares `Flux<@Nullable String>`
- **THEN** the elements are nullable
