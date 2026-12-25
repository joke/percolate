# Spec Delta

## ADDED Requirements

### Requirement: An unknown value of an option is an error

An option with a fixed list of values SHALL accept only these values. A different value SHALL be a compile error that names the option, the value and the permitted values.

#### Scenario: A spelling error
- **WHEN** the compiler gets `-Apercolate.switch.style=clasic`
- **THEN** the compilation fails, and the error names `AUTO`, `CLASSIC` and `ARROW`

### Requirement: The options of a strategy are supported options

The processor SHALL report the options that a strategy declares as supported options.

#### Scenario: A third-party option
- **WHEN** a third-party strategy declares the option `money.scale`, and the compiler gets a value for it
- **THEN** the compiler reports no warning about an unknown option

### Requirement: An option gives the meaning of unspecified nullness

`-Apercolate.nullness.default` SHALL accept `nonnull` and `nullable`, in upper or lower case. An absent or empty value SHALL be equal to `nonnull`. An unknown value SHALL be an error. The option SHALL be declared by the processor.

#### Scenario: Option absent
- **WHEN** the option is not set
- **THEN** unspecified nullness is `NON_NULL`

#### Scenario: Defensive code is selected
- **WHEN** the option is `nullable` or `NULLABLE`
- **THEN** unspecified nullness is `NULLABLE`

#### Scenario: Unknown value
- **WHEN** `-Apercolate.nullness.default=perhaps` is set
- **THEN** the compilation fails, and the error names the option, the value and the permitted values

### Requirement: An option gives the reaction to hidden annotations

`-Apercolate.nullness.unreadable` SHALL accept `error` and `ignore`, in upper or lower case. An absent or empty value SHALL be equal to `error`. An unknown value SHALL be an error. The option SHALL be declared by the processor.

#### Scenario: Option absent
- **WHEN** the option is not set
- **THEN** hidden annotations are an error (see `nullability`)

#### Scenario: The risk is accepted
- **WHEN** the option is `ignore`
- **THEN** hidden annotations are not an error

#### Scenario: Unknown value
- **WHEN** `-Apercolate.nullness.unreadable=warning` is set
- **THEN** the compilation fails, and the error names the option, the value and the permitted values

### Requirement: A HelperStyle value contains the modifiers of generated members

The `processor` module SHALL define a `HelperStyle` value type carrying the modifiers of every strategy-requested class member, parsed once by `ProcessorOptionsReader` and provided to the generate stage on its own rather than as a `ProcessorOptions` field. The two options always travel together, and the stage that reads them needs nothing else from `ProcessorOptions`, so one value injected directly is both the smaller seam and the honest model.

`HelperStyle` SHALL carry:

- a `MemberVisibility` — parsed from `-Apercolate.helpers.visibility`, defaulting to `private` when the option is absent or empty, case-insensitively. An unknown value is an error. `MemberVisibility` is a new enum in the `processor` module with the constants `PRIVATE`, `PACKAGE`, `PROTECTED` and `PUBLIC`. It SHALL NOT reuse the SPI's `Visibility`, which names scope-input reachability and is unrelated.
- a `boolean` static flag — `true` when `-Apercolate.helpers.static` is absent, and otherwise the value `true` or `false` in any letter case. A different value is an error.

Both are engine-internal options, so both are parsed into a typed value, in accordance with *Strategy-consumed options carry no typed field*. Exactly one parser SHALL exist for each, in `ProcessorOptionsReader`.

#### Scenario: Absent options yield the defaults
- **WHEN** `processingEnv.getOptions()` contains neither key
- **THEN** the produced `HelperStyle` has visibility `private` and its static flag set

#### Scenario: Visibility parses case-insensitively
- **WHEN** `processingEnv.getOptions()` contains the entry `"percolate.helpers.visibility" -> "PROTECTED"`
- **THEN** the produced `HelperStyle` has visibility `protected`

#### Scenario: An unknown visibility is an error
- **WHEN** `-Apercolate.helpers.visibility=wombat` is set
- **THEN** the compilation fails, and the error names the option, the value and the permitted values

#### Scenario: static defaults to true and is switched off explicitly
- **WHEN** `processingEnv.getOptions()` contains the entry `"percolate.helpers.static" -> "false"`
- **THEN** the produced `HelperStyle` has its static flag cleared

#### Scenario: static parses case-insensitively
- **WHEN** `processingEnv.getOptions()` contains the entry `"percolate.helpers.static" -> "TRUE"`
- **THEN** the produced `HelperStyle` has its static flag set

#### Scenario: The style is injected on its own
- **WHEN** the generate stage's member-plan factory is inspected
- **THEN** it declares a `HelperStyle` dependency and no `ProcessorOptions` dependency

## REMOVED Requirements

### Requirement: The meaning of unspecified nullness is an option
**Reason**: An unknown value is an error.
**Migration**: Correct the value of the option.


### Requirement: The reaction to hidden annotations is an option
**Reason**: An unknown value is an error.
**Migration**: Correct the value of the option.


### Requirement: A HelperStyle value carries the generated-member modifiers
**Reason**: An unknown value is an error.
**Migration**: Correct the value of the option.
