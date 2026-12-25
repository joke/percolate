# Spec Delta

## ADDED Requirements

### Requirement: A rule states its kind

A rule SHALL state what it does with the value: use, copy, call, map a present value, map each element, wrap, convert or build. The engine SHALL order the kinds. A strategy SHALL NOT be able to change this order with a weight.

#### Scenario: A cheap rule of a later case
- **WHEN** a strategy offers to wrap a sequence with the weight 0, and the sequence can be mapped by element
- **THEN** the elements are mapped

### Requirement: A weight counts the steps of a conversion

A weight SHALL compare only conversions of plain values and accessors. `Weights.STEP` SHALL be one step. A strategy MAY add `Weights.TIE_BREAK` to the worse one of two equal conversions.

#### Scenario: Two direct conversions
- **WHEN** two strategies convert `Instant` to `String` in one step, and one of them adds the tie-break
- **THEN** the other one is selected without an ambiguity

## REMOVED Requirements

### Requirement: Source-facing SourceProjection SPI
**Reason**: A sequence states how it is opened.
**Migration**: Declare a sequence or a presence type.

### Requirement: A weight leaves room between two steps
**Reason**: Containers and methods have no weight.
**Migration**: See "A weight counts the steps of a conversion".

### Requirement: Weights.METHOD constant
**Reason**: The structure decides if a method is called.
**Migration**: State the kind "call".

### Requirement: Weights.CONTAINER constant
**Reason**: The structure decides if a container is mapped.
**Migration**: State the kind of the rule.
