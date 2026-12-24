# Spec Delta

## ADDED Requirements

### Requirement: Additional non-null annotations are an option

`-Apercolate.nullness.annotations.nonnull` SHALL declare additional annotations for "non-null". Its format SHALL be the same as the format of `percolate.nullness.annotations.nullable`. The option SHALL be declared by the processor.

#### Scenario: Two annotations
- **WHEN** the option is `com.example.NonNull,org.foo.NotNull`
- **THEN** both annotations have the same effect as the JSpecify `@NonNull`

#### Scenario: Option absent
- **WHEN** the option is not set
- **THEN** only the JSpecify `@NonNull` has this effect

### Requirement: The meaning of unspecified nullness is an option

`-Apercolate.nullness.default` SHALL accept `nonnull` and `nullable`, in upper or lower case. An absent, empty or unknown value SHALL be equal to `nonnull`. The option SHALL be declared by the processor.

#### Scenario: Option absent
- **WHEN** the option is not set
- **THEN** unspecified nullness is `NON_NULL`

#### Scenario: Defensive code is selected
- **WHEN** the option is `nullable` or `NULLABLE`
- **THEN** unspecified nullness is `NULLABLE`

#### Scenario: Unknown value
- **WHEN** the option is `perhaps`
- **THEN** unspecified nullness is `NON_NULL`

### Requirement: The reaction to hidden annotations is an option

`-Apercolate.nullness.unreadable` SHALL accept `error` and `ignore`, in upper or lower case. An absent, empty or unknown value SHALL be equal to `error`. The option SHALL be declared by the processor.

#### Scenario: Option absent
- **WHEN** the option is not set
- **THEN** hidden annotations are an error (see `nullability`)

#### Scenario: The risk is accepted
- **WHEN** the option is `ignore`
- **THEN** hidden annotations are not an error

#### Scenario: Unknown value
- **WHEN** the option is `warning`
- **THEN** hidden annotations are an error

## MODIFIED Requirements

### Requirement: ProcessorOptions exposes customNullableAnnotations

`ProcessorOptions` SHALL carry the settings of the `percolate.nullness.*` options in one value `nullness`, with a field `Set<String> customNullableAnnotations` that carries any additional `@Nullable` annotation FQNs configured by the user. The set SHALL be parsed from the compiler option `-Apercolate.nullness.annotations.nullable=foo.Bar,baz.Qux` (comma-separated FQNs, no whitespace tolerated within an FQN). Absent option yields an empty set.

The parsed set SHALL be wrapped via `Set.copyOf(...)` before storage so the field is immutable.

The `customNullableAnnotations` value SHALL be consumed by the `nullability` capability's `NullabilityAnnotations` provider, which merges these FQNs with the JSpecify defaults.

#### Scenario: Option absent yields empty customNullableAnnotations
- **WHEN** `processingEnv.getOptions()` does not contain `"percolate.nullness.annotations.nullable"`
- **THEN** the produced `ProcessorOptions.nullness.customNullableAnnotations` is an empty `Set`

#### Scenario: Option with one FQN yields a singleton set
- **WHEN** `processingEnv.getOptions()` contains `"percolate.nullness.annotations.nullable" -> "com.example.Nullable"`
- **THEN** the produced `ProcessorOptions.nullness.customNullableAnnotations` equals `Set.of("com.example.Nullable")`

#### Scenario: Option with multiple comma-separated FQNs yields each entry
- **WHEN** `processingEnv.getOptions()` contains `"percolate.nullness.annotations.nullable" -> "com.example.Nullable,org.foo.Optional"`
- **THEN** the produced `ProcessorOptions.nullness.customNullableAnnotations` contains both `"com.example.Nullable"` and `"org.foo.Optional"`

#### Scenario: customNullableAnnotations is immutable
- **WHEN** any caller attempts to mutate `ProcessorOptions.getNullness().getCustomNullableAnnotations()`
- **THEN** the mutation either throws `UnsupportedOperationException` or has no effect on the stored set
- **AND** later reads return the original parsed contents

### Requirement: customNullableAnnotations option is declared

`PercolateProcessor.getSupportedOptions()` SHALL include the string `"percolate.nullness.annotations.nullable"` in its returned set, alongside the existing `"percolate.debug.graphs"`. The set SHALL NOT contain the previous name `"percolate.nullable.annotations"`.

#### Scenario: nullable.annotations option is declared
- **WHEN** `PercolateProcessor.getSupportedOptions()` is invoked
- **THEN** the returned set contains the string `"percolate.nullness.annotations.nullable"`

#### Scenario: The previous name
- **WHEN** a build sets `-Apercolate.nullable.annotations=com.example.Nullable`
- **THEN** the option has no effect, and the compiler reports that no processor recognises it
