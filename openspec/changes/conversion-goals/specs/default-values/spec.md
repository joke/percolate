# Spec Delta

## MODIFIED Requirements

### Requirement: A default is a coalesce Operation

A strategy, not the engine, SHALL emit a total, unary `[coalesce]` Operation when a binding declares `defaultValue`. It SHALL render `requireNonNullElse` for a scalar and `orElse` for an `Optional`, and it SHALL reuse the literal coercion of constants. Its input SHALL be the sub-target that owns the declared source. A default SHALL NOT replace a present value. This SHALL be the only Operation of this strategy.

#### Scenario: A nullable source uses the default
- **WHEN** a `NULLABLE` source feeds a `NON_NULL` premise and the binding declares `defaultValue = "N/A"`
- **THEN** the plan contains a `[coalesce]` Operation that renders `requireNonNullElse`

#### Scenario: An Optional source uses orElse
- **WHEN** the source is `Optional<String>` and the binding declares a default
- **THEN** the `[coalesce]` Operation renders `orElse` with the coerced literal

#### Scenario: An Optional source with a conversion
- **WHEN** the source is `Optional<UUID>`, a conversion to `String` exists, and the binding declares a default
- **THEN** the generated code is `opt.map(…).orElse(…)` and contains no `requireNonNullElse`

#### Scenario: Nothing is emitted without a default
- **WHEN** a `NON_NULL` demand has no declared default
- **THEN** the strategy emits no Operation
