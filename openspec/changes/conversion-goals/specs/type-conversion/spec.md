# Spec Delta

## ADDED Requirements

### Requirement: Conversions form a chain

A conversion SHALL be one step. Conversions of different strategies SHALL form a chain without a strategy for each pair of types. A chain SHALL be finite.

#### Scenario: Two steps
- **WHEN** `int` feeds a `Long`, and only a step from `int` to `long` and a step from `long` to `Long` exist
- **THEN** the generated code uses both steps

#### Scenario: Boxing and unboxing
- **WHEN** one strategy boxes a type and a different one unboxes it
- **THEN** the search ends, and the plan contains no cycle

## REMOVED Requirements

### Requirement: Conversions are unary Operations composing through deduped Values
**Reason**: There are no values with an identity.
**Migration**: See "Conversions form a chain".
