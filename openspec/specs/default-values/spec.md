# Default Values Spec

## Purpose

Defines the `@Map defaultValue` member and the `[coalesce]` form of the `NullnessCrossing` built-in strategy that supplies a fallback used only when a source value is absent (there is no separate `DefaultValue` strategy — coalesce is folded into `NullnessCrossing`). A default never replaces a present source value; it coalesces target-side per source kind (`requireNonNullElse` for a nullable scalar, `orElse` for an `Optional`), reusing the constant literal-coercion to the target type; a type without literals gets the value that the text converts to. A default applies after the conversion, and it never changes a value that is present. A default on a source that can never be absent (a `NON_NULL` reference or a primitive) is accepted and has no effect. An uncoercible default is refused by the crossing strategy itself. Coalesced values are non-null by construction.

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

### Requirement: A default is a coalesce rule

A strategy, not the engine, SHALL give a total `[coalesce]` rule with one premise when a binding declares `defaultValue`. It SHALL render `requireNonNullElse` for a scalar and `orElse` for an `Optional`, and it SHALL reuse the literal coercion of constants. Its premise SHALL be the pseudo member that owns the declared source. A default SHALL NOT replace a present value. This SHALL be the only rule of this strategy.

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

### Requirement: A default applies when the source of a conversion is absent

A `defaultValue` SHALL apply when a `NULLABLE` source has a conversion before the target. A `null` source SHALL then give the default, and the conversion SHALL NOT be called.

#### Scenario: A nullable source with a conversion
- **WHEN** a binding declares `defaultValue = "x"`, its source is `@Nullable UUID`, and `String conv(UUID id)` produces the target
- **THEN** a `null` source gives `"x"`, and no diagnostic is reported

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

### Requirement: A default applies to a nullable conversion result

A `defaultValue` SHALL apply when a conversion of the bound source gives a `NULLABLE` result. An `Optional` source SHALL be coalesced only once.

#### Scenario: A nullable conversion result falls back
- **WHEN** a binding declares `defaultValue = "N/A"` and its conversion method returns `@Nullable String`
- **THEN** the generated code applies `requireNonNullElse` to the result of the call, and no diagnostic is reported

#### Scenario: An Optional source is coalesced once
- **WHEN** a binding declares a default and its source is `Optional<String>`
- **THEN** the generated code contains `orElse` and no `requireNonNullElse` for this binding
