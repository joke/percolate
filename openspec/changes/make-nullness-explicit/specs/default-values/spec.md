# Spec Delta

## ADDED Requirements

### Requirement: A default is a coalesce Operation

A strategy, not the engine, SHALL emit a total, unary `[coalesce]` Operation when a binding declares `defaultValue`. It SHALL render `requireNonNullElse` for a scalar and `orElse` for an `Optional`, and it SHALL reuse the literal coercion of constants. Its input SHALL be the sub-target that owns the declared source. A default SHALL NOT replace a present value. This SHALL be the only Operation of this strategy.

#### Scenario: A nullable source uses the default
- **WHEN** a `NULLABLE` source feeds a `NON_NULL` port and the binding declares `defaultValue = "N/A"`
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

### Requirement: A default for a value that is never null is accepted

If the source of a binding with a `defaultValue` can never be absent, the compilation SHALL succeed and the generated code SHALL use the source value.

#### Scenario: A non-null source
- **WHEN** a binding declares a `defaultValue` for a `NON_NULL` source
- **THEN** no diagnostic is reported, and the target gets the source value

### Requirement: A default applies when the source of a conversion is absent

A `defaultValue` SHALL apply when a `NULLABLE` source has a conversion before the target. A `null` source SHALL then give the default, and the conversion SHALL NOT be called.

#### Scenario: A nullable source with a conversion
- **WHEN** a binding declares `defaultValue = "x"`, its source is `@Nullable UUID`, and `String conv(UUID id)` produces the target
- **THEN** a `null` source gives `"x"`, and no diagnostic is reported

## REMOVED Requirements

### Requirement: A default on a non-absent source is a dead default
**Reason**: The processor never reported this case for a reference type, and such a default is harmless.
**Migration**: None. See "A default for a value that is never null is accepted".

### Requirement: A default is the coalesce Operation on the nullness crossing
**Reason**: The requirement described the choice between `requireNonNull` and `coalesce`. Only `coalesce` remains.
**Migration**: See "A default is a coalesce Operation".
