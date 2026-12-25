# Spec Delta

## ADDED Requirements

### Requirement: A refusal belongs to a goal and a strategy

A refusal SHALL be recorded for the goal that the strategy was asked for. Its text SHALL be created for the place that the error names, because one goal can have more than one place.

#### Scenario: One goal at two places
- **WHEN** two properties need the same refused conversion
- **THEN** the error names a property of the target and not the goal

## REMOVED Requirements

### Requirement: Refusals SHALL be anchored on the demanded Value
**Reason**: A goal has no location.
**Migration**: See "A refusal belongs to a goal and a strategy".

### Requirement: A type variable MAY carry a bound that refuses a grounding
**Reason**: There are no type variables.
**Migration**: The strategy reads the source and gives a refusal.
