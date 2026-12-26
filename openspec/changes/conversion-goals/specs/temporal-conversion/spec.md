# Spec Delta

## MODIFIED Requirements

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
