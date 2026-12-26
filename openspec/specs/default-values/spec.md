# Default Values Spec

## Purpose

Defines the `@Map defaultValue` member and the `[coalesce]` form of the `NullnessCrossing` built-in strategy that supplies a fallback used only when a source value is absent (there is no separate `DefaultValue` strategy — coalesce is folded into `NullnessCrossing`). A default never replaces a present source value; it coalesces target-side per source kind (`requireNonNullElse` for a nullable scalar, `orElse` for an `Optional`), reusing the literals of constants, which the `TextForm` of the target type gives; a type without a form gets the value that the text converts to. A default applies after the conversion, and it never changes a value that is present. A default on a source that can never be absent (a `NON_NULL` reference or a primitive) is accepted and has no effect. An uncoercible default is refused by the crossing strategy itself. Coalesced values are non-null by construction.

## Requirements

### Requirement: @Map defaultValue member declares an absent-source fallback

`@Map` SHALL expose an optional `String defaultValue()` member with an empty-string default. Presence SHALL be decided by whether the member was **written**, never by comparing against that default: a written `defaultValue` declares a fallback used **only when the source value is absent**. The binding's source path is unchanged; the default never replaces a present source value. An empty-string default (`defaultValue = ""`) SHALL be a legitimate present value, distinct from absent.

#### Scenario: A present default declares a fallback for an existing source
- **WHEN** an abstract method is annotated with `@Map(target = "name", source = "in.name", defaultValue = "unknown")`
- **THEN** the binding retains its source path `in.name`
- **AND** carries a `defaultValue` input whose value is `"unknown"`

#### Scenario: Empty-string default is present, not absent
- **WHEN** a directive declares `@Map(target = "note", source = "in.note", defaultValue = "")`
- **THEN** the binding carries a `defaultValue` input whose value is the empty string
- **AND** it is NOT treated as absent, because the member was written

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

### Requirement: An uncoercible default is refused by the crossing strategy

The crossing strategy SHALL refuse, with a message naming the value and the type and carrying the `defaultValue`
input's `Subject`, when a `defaultValue` is declared for a demand it recognises but the literal cannot be coerced
to the target type. It SHALL NOT emit a diagnostic itself.

#### Scenario: An uncoercible default is refused with a reason
- **WHEN** a binding declares `defaultValue = "abc"` for a nullable `Integer` target
- **THEN** the crossing strategy returns a refusal naming the value and the type, positioned at the `defaultValue` literal

#### Scenario: A coercible default produces the coalesce and stamps its input
- **WHEN** a binding declares a coercible `defaultValue` for a nullable source
- **THEN** the crossing produces the coalesce operation and stamps the `defaultValue` input consumed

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

The text of a `defaultValue` SHALL be a literal of the target type if a form exists for this type (see `text-conversion`). If no form exists, percolate SHALL convert the text as a `String` source with the options of the binding. In all other cases the compilation SHALL fail.

#### Scenario: A number
- **WHEN** a `@Nullable String` feeds an `int` through a method, and the binding declares `defaultValue = "5"`
- **THEN** a `null` source gives 5, and the method is not called

#### Scenario: A target without a literal
- **WHEN** the target is a `Money` without a form, and the mapper has `Money parse(String s)`
- **THEN** the default is the result of `parse` for the text

#### Scenario: A date with a format
- **WHEN** a `@Nullable LocalDate` feeds a `LocalDate`, and the binding declares `defaultValue = "01.01.20"` and `format = "dd.MM.yy"`
- **THEN** a `null` source gives 2020-01-01

#### Scenario: An enum
- **WHEN** a `@Nullable Status` feeds a `Status`, and the binding declares `defaultValue = "ACTIV"`, which is no constant
- **THEN** the compilation fails, also if the mapper has the method `Status parse(String s)`

#### Scenario: A decimal number
- **WHEN** a `@Nullable BigDecimal` feeds a `BigDecimal`, and the binding declares `defaultValue = "1.50"`
- **THEN** a `null` source gives the value `1.50` with two digits after the point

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
