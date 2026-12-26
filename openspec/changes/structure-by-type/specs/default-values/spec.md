# Spec Delta

## ADDED Requirements

### Requirement: A default applies after the conversion

If a binding declares a `defaultValue`, percolate SHALL convert a present value as without the default, and SHALL use the default only if the source is absent or if the result of the conversion is `null`. A method that does not accept `null` SHALL NOT be called for an absent source. A method that accepts `null` and returns a value that is never `null` SHALL NOT be called for an absent source either, because the default would then have no effect. A method with a `@Nullable` parameter and a `@Nullable` result is a method for the pair of the binding and is called.

#### Scenario: A present value with a format
- **WHEN** a `@Nullable LocalDate` feeds a `LocalDate`, the binding declares `format = "dd.MM.yy"` and a default, and the source is 1950-06-07
- **THEN** the target is 1950-06-07

#### Scenario: An absent source with a conversion
- **WHEN** the source is a `@Nullable UUID`, and `String conv(UUID id)` produces the target
- **THEN** a `null` source gives the default, and `conv` is not called

#### Scenario: A method that accepts null beside a default
- **WHEN** the source is `@Nullable`, the mapper has `C conv(@Nullable A a)`, and the binding declares a default
- **THEN** a `null` source gives the default

#### Scenario: A nullable conversion result
- **WHEN** the conversion method returns `null` for a present value
- **THEN** the target gets the default

#### Scenario: A source that is never absent
- **WHEN** a binding declares a default for a source that cannot be absent
- **THEN** the compilation succeeds, and the generated code uses the converted source

### Requirement: A default is a value of the target type

The text of a `defaultValue` SHALL be a literal of the target type. If the target type has no literal, percolate SHALL convert the text as a `String` source with the options of the binding. In all other cases the compilation SHALL fail.

#### Scenario: A number
- **WHEN** a `@Nullable String` feeds an `int` through a method, and the binding declares `defaultValue = "5"`
- **THEN** a `null` source gives 5, and the method is not called

#### Scenario: A target without a literal
- **WHEN** the target is a `Money`, and the mapper has `Money parse(String s)`
- **THEN** the default is the result of `parse` for the text

#### Scenario: A date with a format
- **WHEN** a `@Nullable LocalDate` feeds a `LocalDate`, and the binding declares `defaultValue = "01.01.20"` and `format = "dd.MM.yy"`
- **THEN** a `null` source gives 2020-01-01

## REMOVED Requirements

### Requirement: A declared default is a part of each route
**Reason**: The default was a part of the competition of routes and could change a present value.
**Migration**: See "A default applies after the conversion".

### Requirement: A default applies when the source of a conversion is absent
**Reason**: The default was a part of the competition of routes and could change a present value.
**Migration**: See "A default applies after the conversion".

### Requirement: A default applies to a nullable conversion result
**Reason**: The default was a part of the competition of routes and could change a present value.
**Migration**: See "A default applies after the conversion".

## MODIFIED Requirements

### Requirement: A default is a coalesce rule

A strategy, not the engine, SHALL give a total `[coalesce]` rule when a binding declares `defaultValue`. It SHALL render `requireNonNullElse` for a scalar and `orElse` for an `Optional`, and it SHALL reuse the literal coercion of constants. Its first premise SHALL be the pseudo member that owns the declared source. For a target type without literals, a second premise SHALL give the value of the text. A default SHALL NOT replace a present value. This SHALL be the only rule of this strategy.

#### Scenario: A nullable source uses the default
- **WHEN** a `NULLABLE` source feeds a `NON_NULL` premise and the binding declares `defaultValue = "N/A"`
- **THEN** the plan contains a `[coalesce]` rule that renders `requireNonNullElse`

#### Scenario: An Optional source uses orElse
- **WHEN** the source is `Optional<String>` and the binding declares a default
- **THEN** the `[coalesce]` rule renders `orElse` with the coerced literal

#### Scenario: An Optional source with a conversion
- **WHEN** the source is `Optional<UUID>`, a conversion to `String` exists, and the binding declares a default
- **THEN** the generated code is `opt.map(…).orElse(…)` and contains no `requireNonNullElse`

#### Scenario: Nothing is emitted without a default
- **WHEN** a `NON_NULL` goal has no declared default
- **THEN** the strategy gives no rule
