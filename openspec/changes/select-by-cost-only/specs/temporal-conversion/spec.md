# Spec Delta

## MODIFIED Requirements

### Requirement: The zone bridge is the only zone-consuming hop

The single `Instant ⇄ LocalDateTime` **zone bridge** SHALL be the only hop between two temporal types that reads a zone; it SHALL
implement `ExpansionStrategy` directly, read the resolved zone (per the zone-resolution requirement), bake it
into the generated code, and **stamp `"zone"` as consumed** on its `OperationSpec`. The conversion between a text and an `Instant` also reads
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
