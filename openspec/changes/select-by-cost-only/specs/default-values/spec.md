# Spec Delta

## ADDED Requirements

### Requirement: A declared default is a part of each route

If a binding declares a `defaultValue`, each route from its source to its target SHALL contain the coalesce. No cost, weight or order SHALL select a route without it. Percolate MAY convert the value before and after the coalesce. If both places need the same steps, the coalesce SHALL come first. This SHALL apply in the same way to code with and without null marking.

#### Scenario: Equal types without null marking
- **WHEN** a `String` source without a declared nullness feeds a `String` slot, and the binding declares a default
- **THEN** the generated code applies `requireNonNullElse`

#### Scenario: A conversion before the default
- **WHEN** a conversion method from `UUID` returns a `String` without a declared nullness, and the binding declares a default
- **THEN** the generated code applies the default to the result of the call

#### Scenario: A conversion after the default
- **WHEN** a `String` source feeds a slot of type `Q` through `Q conv(String s)`, and the binding declares a default that is not a literal of `Q`
- **THEN** the generated code applies the default to the source and gives the result to `conv`

#### Scenario: A source that is never absent
- **WHEN** a binding declares a default for a `NON_NULL` or a primitive source
- **THEN** the compilation succeeds, no diagnostic is reported, and the generated code uses the source value

#### Scenario: A default together with a format
- **WHEN** a binding declares a `defaultValue` and a `format`, and its source is a `@Nullable String` for a `LocalDate`
- **THEN** both values are used, and neither is reported as without an effect

#### Scenario: The internal argument is not visible
- **WHEN** an error for a binding with a default is reported
- **THEN** the error names the target that the author wrote and contains no internal name

## MODIFIED Requirements

### Requirement: A default is the coalesce Operation on the nullness crossing

A **strategy** (not the engine) SHALL emit a `[coalesce]` Operation when a binding's directive
declares `defaultValue`: a unary, total Operation to a `NON_NULL` target Value, rendering
`requireNonNullElse` for a nullable scalar and `orElse` for an `Optional`, reusing constant
literal-coercion for the fallback. The strategy reads the `defaultValue` from the demand context
(`graph-expansion` carries the directive on the demand). The input of the Operation SHALL be a sub-target
that owns the declared source of the binding, so a route without the default has no source. A default never
replaces a present source value. If a scalar and an `Optional` form are both possible, the usual cost decides.

#### Scenario: Default replaces requireNonNull on the crossing
- **WHEN** a NULLABLE source feeds a NON_NULL port and the binding declares `defaultValue = "N/A"`
- **THEN** the crossing strategy emits a `[coalesce]` Operation rendering `requireNonNullElse`, and no
  `[requireNonNull]` Operation is selected for that binding

#### Scenario: Optional source coalesces with orElse
- **WHEN** the source is `Optional<String>` and the binding declares a default
- **THEN** the `[coalesce]` Operation renders `orElse` with the coerced literal

## REMOVED Requirements

### Requirement: A default on a non-absent source is a dead default
**Reason**: The declared source belongs to an argument now, so the default is a part of each route and always has an operation. A default for a value that is never absent is harmless.
**Migration**: None. The source value is always used. Such a default can be removed.
