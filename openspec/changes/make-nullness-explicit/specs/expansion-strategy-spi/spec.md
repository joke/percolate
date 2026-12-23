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

### Requirement: A port can demand a nullable source

A strategy SHALL be able to declare a port that binds only a source with the declared nullness `NULLABLE`. If the supply of the demand has a different nullness, the operation SHALL NOT apply. At a return value, such a port SHALL bind only if the scope has exactly one input that is not a named input.

#### Scenario: A non-null source does not bind
- **WHEN** the port is offered for a demand whose source is `NON_NULL` or `UNKNOWN`
- **THEN** the operation does not apply

#### Scenario: Two mapped parameters
- **WHEN** the port is offered for the return value of a method with two mapped parameters
- **THEN** the operation does not apply

## REMOVED Requirements

### Requirement: Nullness crossings and source accessors are strategies
**Reason**: The requirement prescribed the `requireNonNull` crossing and its two forms.
**Migration**: See "Nullness handling and source accessors are strategies". A strategy that produces a nullable result needs no change.
