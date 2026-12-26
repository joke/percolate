# Spec Delta

## ADDED Requirements

### Requirement: SQL dates and times convert without an exception

A `java.sql.Date` SHALL convert as a `LocalDate`, a `java.sql.Time` as a `LocalTime`, and a `java.sql.Timestamp` as an `Instant`.

#### Scenario: A SQL date
- **WHEN** a `java.sql.Date` of 2020-01-01 feeds a `LocalDate`
- **THEN** the target is 2020-01-01

#### Scenario: A SQL timestamp
- **WHEN** a `java.sql.Timestamp` feeds an `Instant`
- **THEN** the mapper compiles without an ambiguity, and the target is the same point in time

#### Scenario: A SQL timestamp with a format
- **WHEN** a `java.sql.Timestamp` feeds a `String` with `format = "yyyy-MM-dd"`
- **THEN** the mapper compiles without an ambiguity

### Requirement: A format and a zone are checked by the compiler

An invalid pattern in `format` and an unknown zone in `zone` or in `percolate.time.zone` SHALL be compile errors at the declaration.

#### Scenario: An invalid pattern
- **WHEN** a binding declares `format = "yyyy-qq-RRR{"`
- **THEN** the compilation fails, and the error names the pattern

#### Scenario: An unknown zone
- **WHEN** a binding declares `zone = "Europ/Berlin"`
- **THEN** the compilation fails, and the error names the zone
