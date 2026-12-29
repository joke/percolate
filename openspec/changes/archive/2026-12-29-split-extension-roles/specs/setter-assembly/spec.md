# Spec Delta

## MODIFIED Requirements

### Requirement: Setter assembly ships as one built-in strategy without a convention hierarchy

`SetterAssembly` SHALL ship in `percolate-strategies-builtin` as a `final` class implementing `Construction` directly and registered through the ordinary service loader. It SHALL NOT introduce an abstract convention base, because it ships exactly one convention.

The JavaBean `setX` naming SHALL be the only supported convention. No other mutator naming is recognised.

#### Scenario: The strategy is a plain final built-in
- **WHEN** `SetterAssembly` is inspected
- **THEN** it is a `final` class implementing `Construction` and declares no abstract convention hook

#### Scenario: Only the setX convention is recognised
- **WHEN** `Person` exposes a mutator named `name(String)` rather than `setName(String)`
- **THEN** the declared child `name` finds no matching setter and the strategy offers nothing
