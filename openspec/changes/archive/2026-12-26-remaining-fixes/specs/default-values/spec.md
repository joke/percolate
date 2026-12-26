# Spec Delta

## ADDED Requirements

### Requirement: A default fills an empty presence target

If the target of a binding with a `defaultValue` is a presence type, the default SHALL be a value of the content type, and the target SHALL hold it if the source is absent: `null` or empty. The presence type SHALL express this through the SPI, without a blocking call. A presence type that cannot express it SHALL be a compile error at the `defaultValue`.

#### Scenario: An empty Optional
- **WHEN** an empty `Optional<String>` feeds an `Optional<String>` with `defaultValue = "d"`
- **THEN** the target is `Optional.of("d")`

#### Scenario: An empty Mono
- **WHEN** a `Mono<String>` that completes without a value feeds a `Mono<String>` with `defaultValue = "d"`
- **THEN** the target emits `d`, and the mapper does not block

#### Scenario: A presence type of a third party that cannot be read
- **WHEN** the target is a presence type whose value cannot be read and that gives no form of its own for a default
- **THEN** the compilation fails and says that the type cannot give a value if it is empty

## MODIFIED Requirements

### Requirement: A default is a coalesce rule

A strategy, not the engine, SHALL give a total `[coalesce]` rule when a binding declares `defaultValue`. It SHALL render `requireNonNullElse` for a scalar and `orElse` for an `Optional`, and it SHALL reuse the literal coercion of constants. Its first premise SHALL be the pseudo member that owns the declared source. For a target type without literals, a second premise SHALL give the value of the text. A default SHALL NOT replace a present value. This SHALL be the only rule of this strategy. For a target that is a presence type, the rule SHALL give a container whose content is the default if the source is absent, as the requirement "A default fills an empty presence target" says.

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
