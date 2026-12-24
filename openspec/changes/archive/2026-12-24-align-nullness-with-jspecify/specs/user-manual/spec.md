# Spec Delta

## ADDED Requirements

### Requirement: The manual documents how nullness is read

The nullness page SHALL give the order of the rules for one position, and the meaning of code without null marking for both values of `percolate.nullness.default`, each with generated code. The compile-time-switches page SHALL document the four `percolate.nullness` options.

#### Scenario: The reader has code without annotations
- **WHEN** a reader looks for code without null marking
- **THEN** the page shows the generated code of one mapper for `nonnull` and for `nullable`

#### Scenario: The reader uses older annotations
- **WHEN** a reader looks for an annotation that is permitted only on methods, fields and parameters
- **THEN** the page shows a compiled example that declares it with an option

### Requirement: The manual documents hidden annotations

The manual SHALL state which versions of the JDK hide the type annotations of compiled classes, and SHALL give the compiler argument for Gradle and for Maven. It SHALL document `percolate.nullness.unreadable` and its risk.

#### Scenario: The reader resolves the error
- **WHEN** a reader looks for the error about hidden annotations
- **THEN** the page shows the text of the error and the compiler argument

## MODIFIED Requirements

### Requirement: The manual documents each compile-time processor option

The manual SHALL contain a compile-time-switches reference, co-located in the `processor` module, that
documents each processor option (e.g. `docTags`, `locals.final`/`locals.var`, `parameters.final`,
`methods.final`, `classes.final`, `nullness.annotations.nullable`, `debug.graphs`) with a worked example and the
**generated output that shows the option's effect**, single-sourced from real generation. The
`classes.final` entry SHALL note that its default changed from the previously unconditional final class.

#### Scenario: Each switch shows its effect
- **WHEN** the compile-time-switches page is read
- **THEN** each documented option shows an example and its materialised generated output demonstrating the
  option's effect

#### Scenario: The three finality switches appear in the switches reference
- **WHEN** the compile-time-switches reference is inspected
- **THEN** it documents `-Apercolate.parameters.final`, `-Apercolate.methods.final`, and
  `-Apercolate.classes.final`, each with a worked example and its materialised generated output
- **AND** the `classes.final` entry states that the generated class defaults to non-final, a change from
  prior behavior

### Requirement: The manual gives the migration to explicit nullness

The manual SHALL contain a migration section for release 2.0.0. It SHALL list each mapping that threw or left out elements before and is a compile error now, with its replacement. It SHALL also list the mappings without null marking that are a compile error now, and the new name of the option for additional annotations.

#### Scenario: The reader migrates a mapper
- **WHEN** a reader looks for a mapper that used `requireNonNull` or `orElseThrow` before
- **THEN** the section shows the conversion method that gives the same behaviour

#### Scenario: The reader migrates code without null marking
- **WHEN** a reader looks for a `@Nullable` value or an `Optional<T>` that feeds a target without null marking
- **THEN** the section states that it is a compile error, and shows the solutions and the option `percolate.nullness.default`

#### Scenario: The reader looks for the previous option
- **WHEN** a reader looks for `percolate.nullable.annotations`
- **THEN** the section gives the new name
