# Temporal Conversion Spec

## Purpose

Defines automatic date/time (temporal) type mapping in `percolate-strategies-builtin`: a two-hub routing scheme (`Instant` for the absolute family, `LocalDateTime` for the local family) that lets the expansion engine compose multi-hop chains through single-hop spoke conversions, a single zone-consuming bridge between the hubs, zone resolution precedence, the auto-converted temporal roster and its no-truncation invariant, and `@Map(format = "…")` String↔temporal parsing/rendering.

## Requirements

### Requirement: Temporal conversions route through two family hubs

The `percolate-strategies-builtin` module SHALL resolve conversions among the temporal roster by authoring only
**single-hop spoke conversions to and from two hub types**, letting the expansion engine compose multi-hop
chains through intermediate goals (as it already does for `int → Long` = widen-then-box). The two
hubs SHALL be `java.time.Instant` for the **absolute** family (`java.util.Date`, `java.sql.Timestamp`,
`OffsetDateTime`, `ZonedDateTime`) and `java.time.LocalDateTime` for the **local** family (`LocalDate`).
Spoke↔hub conversions **within** a family SHALL require no zone. No conversion strategy SHALL enumerate the
N×N pairs directly.

#### Scenario: An absolute-family pair composes through Instant with no zone

- **WHEN** a mapper method demands `Instant` from a `java.util.Date` source
- **THEN** the generated code produces the `Instant` via `Date.toInstant()` (the `Date → Instant` spoke)
- **AND** the result equals the source's instant with no zone applied

#### Scenario: A cross-spoke absolute pair composes through the hub

- **WHEN** a mapper method demands `java.util.Date` from an `OffsetDateTime` source
- **THEN** the generated code routes `OffsetDateTime → Instant → java.util.Date` (spoke to hub, hub to spoke)
- **AND** the produced `Date` represents the same instant as the source

### Requirement: The zone bridge is the only zone-consuming hop

The single `Instant ⇄ LocalDateTime` **zone bridge** SHALL be the only hop between two temporal types that reads a zone; it SHALL
implement `ExpansionStrategy` directly, read the resolved zone (per the zone-resolution requirement), bake it
into the generated code, and **stamp `"zone"` as consumed** on its `Rule`. The conversion between a text and an `Instant` also reads
the zone (see "@Map(format) parses and renders Strings against temporal types"). All spoke conversions
SHALL be `Conversion`-base emissions that read no directive and stamp no option. A cross-family conversion
SHALL cross the bridge exactly once.

#### Scenario: A local-to-absolute conversion crosses the bridge and consumes zone

- **WHEN** a mapper method demands `Instant` from a `LocalDate` source under `@Map(zone = "Europe/Berlin")`
- **THEN** the generated code routes `LocalDate → LocalDateTime (atStartOfDay) → Instant`, applying
  `ZoneId.of("Europe/Berlin")` on the bridge hop
- **AND** the bridge operation stamps `"zone"` consumed, so no unconsumed-option diagnostic is raised

#### Scenario: A zone on an absolute-only path is unconsumed

- **WHEN** a mapper method demands `Instant` from a `java.util.Date` source under `@Map(zone = "Europe/Berlin")`
- **THEN** the winning plan never crosses the zone bridge, so `"zone"` is not consumed
- **AND** the unconsumed-option diagnostic reports `zone` as having no effect

### Requirement: Zone resolution precedence

The zone used by the bridge SHALL be resolved by precedence: (1) a present `@Map(zone = "…")` renders
`ZoneId.of("…")` frozen in the generated code; else (2) a `-Apercolate.time.zone=…` processor option renders
`ZoneId.of("…")` frozen; else (3) the generated code renders `ZoneId.systemDefault()`, resolved at the
consumer's runtime. The processor SHALL NOT read its own build-JVM zone and freeze it into generated code.

The strategy SHALL obtain the option value at step (2) through the generic seam lookup
`ResolveCtx.option("percolate.time.zone")` and interpret the raw value itself. It SHALL NOT read a
feature-named accessor; `ResolveCtx.configuredTimeZone()` no longer exists. The resolution precedence and every
rendered outcome are unchanged — only the read path moves.

#### Scenario: Directive zone wins over the option

- **WHEN** `-Apercolate.time.zone=UTC` is set and a binding declares `@Map(zone = "Europe/Berlin")`
- **THEN** the generated bridge code uses `ZoneId.of("Europe/Berlin")`

#### Scenario: The option zone is read through the generic seam

- **WHEN** `-Apercolate.time.zone=UTC` is set and no binding declares a zone
- **THEN** the strategy reads the value via `ResolveCtx.option("percolate.time.zone")`
- **AND** the generated bridge code uses `ZoneId.of("UTC")`

#### Scenario: Unset zone defers to runtime systemDefault

- **WHEN** neither `@Map(zone = …)` nor `-Apercolate.time.zone` is set for a cross-family conversion
- **THEN** the generated bridge code uses `ZoneId.systemDefault()`
- **AND** no literal zone id from the build machine appears in the generated source

#### Scenario: No feature-named zone accessor remains

- **WHEN** the temporal strategy's source is inspected
- **THEN** it contains no call to `configuredTimeZone()`

### Requirement: Temporal auto roster and no-truncation invariant

Automatic temporal conversion SHALL cover exactly `java.util.Date`, `java.time.Instant`, `java.sql.Timestamp`,
`java.time.OffsetDateTime`, `java.time.ZonedDateTime`, `java.time.LocalDate`, and `java.time.LocalDateTime`.
Partial temporal types — `LocalTime`, `Year`, `YearMonth`, `MonthDay` — and epoch `long` SHALL NOT be
auto-converted (they remain user-helper territory resolved via `MethodCallBridge`). A hub SHALL be the widest
type in its family, so a hub SHALL NEVER silently drop a source time-of-day; a `00:00:00` value SHALL appear
only when the **source** is a `LocalDate` that inherently carried no time.

#### Scenario: A partial type is not auto-converted

- **WHEN** a mapper method demands `Instant` from a `LocalTime` source with no user helper
- **THEN** no temporal strategy produces the target and the demand is reported unresolved

#### Scenario: A cross-spoke conversion preserves the instant

- **WHEN** a mapper method demands `ZonedDateTime` from an `OffsetDateTime` source
- **THEN** the produced value denotes the same instant as the source (routed through `Instant`), with the
  time-of-day preserved rather than reset to `00:00:00`

### Requirement: @Map(format) parses and renders Strings against temporal types

A `@Map(format = "…")` directive SHALL enable `String ↔ temporal` production via a strategy that reads the
directive and stamps `"format"` consumed. For a `java.time` target/source the strategy SHALL use a
`java.time.format.DateTimeFormatter` **hoisted once** as a shared `private static final` field (it is immutable
and thread-safe). For a `java.util.Date` or `java.sql.*` target/source the strategy SHALL use a **fresh
per-call** `new java.text.SimpleDateFormat(pattern)` and SHALL NOT hoist it (it is not thread-safe).

For an `Instant` the strategy SHALL convert in one step and SHALL give the resolved zone to the formatter (see "Zone
resolution precedence"). The step SHALL stamp both `"format"` and `"zone"` consumed. A pattern without a time does
not describe an `Instant`, so the parse fails at run time.

#### Scenario: Parsing a String into a java.time type uses a hoisted formatter

- **WHEN** a mapper method demands `LocalDate` from a `String` source under `@Map(format = "yyyy-MM-dd")`
- **THEN** the generated code parses via a shared `private static final DateTimeFormatter` and produces the
  `LocalDate` for `"2026-07-11"` equal to `LocalDate.of(2026, 7, 11)`

#### Scenario: Formatting a legacy Date uses a per-call SimpleDateFormat

- **WHEN** a mapper method demands `String` from a `java.util.Date` source under `@Map(format = "yyyy-MM-dd")`
- **THEN** the generated code constructs a new `SimpleDateFormat("yyyy-MM-dd")` at the call site (not a shared
  field) and renders the formatted date

#### Scenario: Formatting an Instant uses the zone in one step

- **WHEN** a mapper method demands `String` from an `Instant` source under `@Map(format = "yyyy-MM-dd HH:mm", zone = "Europe/Berlin")`
- **THEN** the generated code formats with the hoisted formatter and `withZone(ZoneId.of("Europe/Berlin"))`, without a second temporal type
- **AND** neither `format` nor `zone` is reported as without an effect

### Requirement: A parse with a declared format is a normal conversion

The parsing of a text with a `format` that the binding declares SHALL NOT be a partial operation. Its weight SHALL decide against other routes, as for each conversion.

#### Scenario: An unrelated method in the mapper
- **WHEN** a binding with a `format` maps a `String` to a `LocalDate`, and the mapper has a method `LocalDateTime x(String s)`
- **THEN** the generated code parses the text with the format, and does not call `x`

#### Scenario: A method for the complete conversion
- **WHEN** the mapper has a method `LocalDate x(String s)` for the same binding
- **THEN** the method wins, and the processor reports that the `format` has no effect

#### Scenario: A legacy date
- **WHEN** a binding with a `format` maps a `String` to a `java.util.Date`
- **THEN** the parse is not a partial operation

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
