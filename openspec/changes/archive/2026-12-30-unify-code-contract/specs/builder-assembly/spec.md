# Spec Delta

## MODIFIED Requirements

### Requirement: Builder codegen renders one wrapped chained expression

The code of a builder strategy SHALL render a single expression chaining the entry point, one setter call per declared child, and the terminal `build()`. Every chain continuation SHALL carry a JavaPoet `$Z` wrap marker so long generated chains wrap at call boundaries.

Setter calls SHALL be emitted in the demand's declared-children iteration order, which is insertion-ordered, so generated output is deterministic across builds.

Builder arguments SHALL be hoisted to named locals by the existing hoist plan, with no builder-specific handling — a rule with two or more premises already qualifies.

#### Scenario: The chain carries wrap markers
- **WHEN** a builder operation renders with three declared children
- **THEN** a `$Z` wrap marker precedes each setter call and the terminal `build()` call

#### Scenario: Setter order is deterministic
- **WHEN** the same mapper is compiled twice with declared children `{name, age}`
- **THEN** both compilations render the setter calls in the same order

#### Scenario: Arguments hoist like constructor arguments
- **WHEN** a builder rule with two or more premises is generated
- **THEN** each premise's value materialises as a named local, exactly as for a constructor call
