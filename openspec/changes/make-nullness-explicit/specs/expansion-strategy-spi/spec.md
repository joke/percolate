# Spec Delta

## ADDED Requirements

### Requirement: Nullness handling and source accessors are strategies

The default for an absent value, the null-safe mapping and the source accessors SHALL be ordinary `ExpansionStrategy` implementations, registered through the `ServiceLoader`. The first two SHALL answer a produce demand and read only that demand. An accessor SHALL answer a descend demand with one unary Operation for one segment, and SHALL NOT demand a shallower segment again.

#### Scenario: The nullness strategies are service-loadable
- **WHEN** `ServiceLoader.load(ExpansionStrategy.class)` is enumerated
- **THEN** it contains the strategy for defaults and the strategy for the null-safe mapping

#### Scenario: A default accepts a produced value
- **WHEN** no in-scope source has the demanded type, an operation can produce it as `NULLABLE`, and a default is declared
- **THEN** the default consumes the result of that operation

#### Scenario: An accessor descends from an already-landed parent
- **WHEN** the driver descends the `street` segment with the `p.address` `Value` already landed
- **THEN** an accessor strategy emits the `getStreet()` Operation from the landed `address` parent, and demands no parent segment again

### Requirement: The produce demand shows its one declared source

`ProduceDemand` SHALL give the type and the nullness of the one source that the demand can use, or nothing if it has no source. It SHALL NOT give a list, a `Value` or access to the graph. A strategy MAY use it to decide what it offers. The engine SHALL still connect each port.

#### Scenario: A declared path
- **WHEN** a binding has the source `s.u.a`
- **THEN** the demand gives the type and the nullness of the value of that path

#### Scenario: The implicit source of a return value
- **WHEN** a method has one parameter without `@Ambient` and no directive binds its return value
- **THEN** the demand of the return value gives the type and the nullness of that parameter

#### Scenario: No source
- **WHEN** a target has a `constant`, a `defaultValue`, or only nested targets below the return value
- **THEN** the demand gives no source

## REMOVED Requirements

### Requirement: Nullness crossings and source accessors are strategies
**Reason**: The requirement prescribed the `requireNonNull` crossing and its two forms.
**Migration**: See "Nullness handling and source accessors are strategies". A strategy that produces a nullable result needs no change.
