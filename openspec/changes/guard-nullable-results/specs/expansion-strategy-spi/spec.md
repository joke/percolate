# Spec Delta

## ADDED Requirements

### Requirement: The produce demand gives the nullness of an element type

`ProduceDemand` SHALL give the nullness of an element type of the demanded container. The answer SHALL come from the single nullness rule of the processor, applied at the type that declares the mapper method. A strategy SHALL NOT read an annotation to find this nullness.

#### Scenario: An explicit annotation is found
- **WHEN** a strategy asks for the nullness of the element of `List<@Nullable B>`
- **THEN** the answer is `NULLABLE`

#### Scenario: A null-marked mapper
- **WHEN** a strategy asks for the nullness of the element of `List<B>` and the mapper is null-marked
- **THEN** the answer is `NON_NULL`

#### Scenario: A mapper without null marking
- **WHEN** a strategy asks for the nullness of the element of `List<B>` and nothing marks the mapper
- **THEN** the answer is `UNKNOWN`

## MODIFIED Requirements

### Requirement: Nullness crossings and source accessors are strategies

Nullness crossings and source accessors SHALL be ordinary `ExpansionStrategy` implementations, not
engine-resident productions, registered through the existing `ServiceLoader` / `@AutoService` mechanism. A
crossing strategy is a **producer** (overriding `expand`): keyed on the demanded target it over-emits the
crossings that can produce it — a partial `[requireNonNull]` for a `NON_NULL` reference-scalar demand and (with a
declared `defaultValue`) total `[coalesce]` forms — each over a **reuse-only** input port the driver binds to the
in-scope nullable scalar / `Optional<T>` source (or the operation does not apply). After these forms it SHALL offer
the `[requireNonNull]` and the scalar `[coalesce]` again over an input that an operation can produce, so that a
nullable result is guarded too; at equal cost the form over an in-scope source wins. It reads the slot name and any
`defaultValue` from the produce demand and reads no candidate. A source accessor is an **accessor** (overriding
`descend`): given a concrete parent type and one segment it emits one unary accessor `Operation` whose output
type it discovers; the driver lands it forward (parent already materialised) and walks to the next segment. An
accessor SHALL NOT re-demand a shallower `SourceLocation` (no backward parent re-demand).

#### Scenario: requireNonNull is a service-loadable producer strategy
- **WHEN** `ServiceLoader.load(ExpansionStrategy.class)` is enumerated
- **THEN** the nullness-crossing strategy is present, and for a `NON_NULL` reference-scalar produce demand it
  emits `[requireNonNull]` (and `[coalesce]` when the directive declares a default) over reuse-only ports

#### Scenario: A crossing accepts a produced value
- **WHEN** no in-scope source has the demanded type, and an operation can produce it as `NULLABLE`
- **THEN** the crossing consumes the result of that operation

#### Scenario: An accessor descends from an already-landed parent
- **WHEN** the driver descends the `street` segment with the `p.address` `Value` already landed
- **THEN** an accessor strategy emits the `getStreet()` Operation producing `SourceLocation[p, address, street]`
  from the landed `address` parent, with no re-demand of `SourceLocation[p, address]` and no eager whole-path
  materialization
