# Spec Delta

## ADDED Requirements

### Requirement: An enum converts at each place

An enum SHALL convert to a different enum as a return value, a property, an element, the content of an `Optional` and the argument of a method, with and without a method for this pair, for each value of `switch.style`.

#### Scenario: A property without a method
- **WHEN** a property of the enum `Kind` feeds a property of the enum `Other`, and the mapper has no method for this pair
- **THEN** the mapper compiles, and equal constants are mapped by their names

### Requirement: The strategy selects the form of the switch

The generated conversion SHALL render as a classic switch statement (Java 11-compatible) or a modern switch
expression, chosen by the `switch.style` option. `AUTO` SHALL select the modern arrow expression when the target
`SourceVersion` is Java 14 or later and the classic statement otherwise. `CLASSIC` SHALL always render the classic
statement; `ARROW` SHALL always render the modern expression. This selection SHALL be made by the enum conversion
strategy; the engine SHALL make no part of it.

The strategy SHALL obtain the option value through the generic seam lookup
`ResolveCtx.option("percolate.switch.style")`, reached from its render context's `resolveCtx()`, and SHALL parse
the raw value itself (an absent value means `AUTO`, and an unknown value is an error). It SHALL NOT read a feature-named accessor;
`BodyRenderContext.switchStyle()` no longer exists.

#### Scenario: AUTO on a Java 11 target renders a classic switch statement
- **WHEN** `switch.style` is absent (AUTO) and the target is Java 11
- **THEN** the generated body is a classic switch statement compilable on Java 11

#### Scenario: AUTO on a Java 17 target renders a modern switch expression
- **WHEN** `switch.style` is absent (AUTO) and the target is Java 17
- **THEN** the generated body is a modern arrow switch expression

#### Scenario: Explicit CLASSIC renders the classic statement regardless of target
- **WHEN** `switch.style` is `CLASSIC` and the target is Java 17
- **THEN** the generated body is a classic switch statement

#### Scenario: The style is read through the generic seam
- **WHEN** the enum conversion codegen resolves the effective switch style
- **THEN** it reads the raw value via `resolveCtx().option("percolate.switch.style")` and parses it itself
- **AND** its source contains no call to a `switchStyle()` accessor on the render context

#### Scenario: An unknown style is an error
- **WHEN** `-Apercolate.switch.style=nonsense` is set
- **THEN** the compilation fails, and the error names the option, the value and the permitted values

## REMOVED Requirements

### Requirement: The generated switch form is selected by the strategy from switch.style
**Reason**: An unknown value is an error.
**Migration**: Correct the value of the option.
