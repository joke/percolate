# Spec Delta

## ADDED Requirements

### Requirement: A default is a coalesce Operation

A strategy, not the engine, SHALL emit a total, unary `[coalesce]` Operation when a binding declares `defaultValue` and its value can be `null` or an empty `Optional`. It SHALL render `requireNonNullElse` for a scalar and `orElse` for an `Optional`, and it SHALL reuse the literal coercion of constants. Without a declared default the strategy SHALL emit nothing. A default SHALL NOT replace a present value.

#### Scenario: A nullable source uses the default
- **WHEN** a `NULLABLE` source feeds a `NON_NULL` port and the binding declares `defaultValue = "N/A"`
- **THEN** the plan contains a `[coalesce]` Operation that renders `requireNonNullElse`

#### Scenario: An Optional source uses orElse
- **WHEN** the source is `Optional<String>` and the binding declares a default
- **THEN** the `[coalesce]` Operation renders `orElse` with the coerced literal

#### Scenario: Nothing is emitted without a default
- **WHEN** a `NON_NULL` demand has no declared default
- **THEN** the strategy emits no Operation

### Requirement: A default applies when the source of a conversion is absent

A `defaultValue` SHALL apply when a `NULLABLE` source has a conversion before the target. A `null` source SHALL then give the default, and the conversion SHALL NOT be called.

#### Scenario: A nullable source with a conversion
- **WHEN** a binding declares `defaultValue = "x"`, its source is `@Nullable UUID`, and `String conv(UUID id)` produces the target
- **THEN** a `null` source gives `"x"`, and no diagnostic is reported

## REMOVED Requirements

### Requirement: A default is the coalesce Operation on the nullness crossing
**Reason**: The requirement described the choice between `requireNonNull` and `coalesce`. Only `coalesce` remains.
**Migration**: See "A default is a coalesce Operation".
