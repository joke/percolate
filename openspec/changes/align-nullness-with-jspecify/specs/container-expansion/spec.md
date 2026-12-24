# Spec Delta

## MODIFIED Requirements

### Requirement: Wrap and unwrap are total plain Operations

Wrapping and unwrapping SHALL be plain, unary, total Operations without a child scope. `unwrap` of an `Optional` SHALL render `orElse(null)` and SHALL have a `NULLABLE` result. The generated code SHALL NOT contain `orElseThrow`.

#### Scenario: Wrap emits no child scope
- **WHEN** `T` to `Optional<T>` is produced by wrapping
- **THEN** the emitted Operation declares no child scope and is total

#### Scenario: Unwrap to a nullable or unmarked target
- **WHEN** an `Optional<T>` feeds a `@Nullable T`, or a `T` without null marking and `percolate.nullness.default` is `nullable`
- **THEN** an empty `Optional` gives `null`

#### Scenario: Unwrap to a non-null target
- **WHEN** an `Optional<T>` feeds a non-null `T`, or a `T` without null marking and `percolate.nullness.default` is not set, and the binding has no default
- **THEN** the compilation fails

### Requirement: Cross-kind and flatten conversions emerge from single-kind Operations

Percolate SHALL produce cross-kind conversions (`List` to `Set`) and flatten conversions (`List<List<A>>` to `List<B>`) from single-kind Operations over a shared intermediate, with no dedicated Operation. No container and no engine component SHALL contain logic for more than one kind. A conversion SHALL NOT leave out an element.

#### Scenario: Mismatched nesting composes from single-kind Operations
- **WHEN** `List<List<A>>` to `Optional<Set<B>>` is demanded with the outer `List` as the only source
- **THEN** each Operation of the plan is single-kind or kind-free, and the result contains each element

#### Scenario: A list of Optional values is not flattened
- **WHEN** a `List<Optional<A>>` feeds a `List<A>` with non-null elements
- **THEN** the compilation fails, because an empty element would disappear without an error

#### Scenario: A list of Optional values without null marking
- **WHEN** a `List<Optional<A>>` feeds a `List<A>` and nothing marks the mapper
- **THEN** the compilation fails if `percolate.nullness.default` is not set
- **AND** the list contains `null` for each empty element if the option is `nullable`

#### Scenario: An Optional feeds an empty reactive value
- **WHEN** an `Optional<A>` feeds a `Mono<B>` and a conversion from `A` to `B` exists
- **THEN** an empty `Optional` gives an empty `Mono`, and the generated code never gives a `null` `Mono`

### Requirement: Element mapping keeps each element

An element mapping into a collection SHALL demand the target element with its declared nullness. A `null` result SHALL stay in a collection that permits `null` elements. A `NULLABLE` result for a non-null element SHALL be a compile error.

#### Scenario: The target permits null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of `List<@Nullable B>`
- **THEN** the list contains `null` for each `null` result

#### Scenario: The target has non-null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `List<B>`
- **THEN** the compilation fails

#### Scenario: A Flux of non-null elements
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `Flux<B>` and the stream strategies are present
- **THEN** the compilation fails

#### Scenario: A mapper method that is a container mapping
- **WHEN** `List<@Nullable B> map(List<A>)` uses a `@Nullable` conversion from `A` to `B`
- **THEN** the generated code calls the conversion and does not call `map`

#### Scenario: The mapper has no null marking
- **WHEN** a `@Nullable` conversion result feeds the elements of `List<B>` and nothing marks the mapper
- **THEN** the compilation fails if `percolate.nullness.default` is not set
- **AND** the list contains `null` for each `null` result if the option is `nullable`
