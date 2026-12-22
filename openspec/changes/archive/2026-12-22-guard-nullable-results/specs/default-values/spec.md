# Spec Delta

## ADDED Requirements

### Requirement: A default applies to a nullable conversion result

A `defaultValue` SHALL apply when a conversion of the bound source gives a `NULLABLE` result. An `Optional` source SHALL be coalesced only once.

#### Scenario: A nullable conversion result falls back
- **WHEN** a binding declares `defaultValue = "N/A"` and its conversion method returns `@Nullable String`
- **THEN** the generated code applies `requireNonNullElse` to the result of the call, and no diagnostic is reported

#### Scenario: An Optional source is coalesced once
- **WHEN** a binding declares a default and its source is `Optional<String>`
- **THEN** the generated code contains `orElse` and no `requireNonNullElse` for this binding
