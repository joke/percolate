# Spec Delta

## ADDED Requirements

### Requirement: The manual gives the migration to explicit nullness

The manual SHALL contain a migration section for release 2.0.0. It SHALL list each mapping that threw or left out elements before and is a compile error now, with its replacement.

#### Scenario: The reader migrates a mapper
- **WHEN** a reader looks for a mapper that used `requireNonNull` or `orElseThrow` before
- **THEN** the section shows the conversion method that gives the same behaviour

## MODIFIED Requirements

### Requirement: The manual documents nullable conversion results

The nullness page SHALL state the rule that percolate generates no null check that throws. It SHALL show, with a compiled example and its generated output, a `null` value that passes through a conversion, and a `defaultValue`. It SHALL show the three solutions for a contradiction, and the effect of a `@Nullable` result on a list and on an `Optional`.

#### Scenario: The reader finds the guard
- **WHEN** a reader opens the nullness page
- **THEN** it shows a mapper whose conversion is skipped for `null`, and the generated code

#### Scenario: The reader resolves an error
- **WHEN** a reader looks for the error about a nullable source and a non-null target
- **THEN** the page shows a `defaultValue`, a `@Nullable` target, and a method that accepts `null`

#### Scenario: The reader finds the element rules
- **WHEN** a reader looks for `null` results in a list
- **THEN** the page states that `List<B>` is a compile error and that `List<@Nullable B>` keeps them
