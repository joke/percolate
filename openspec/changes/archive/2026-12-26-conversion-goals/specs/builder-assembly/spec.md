# Spec Delta

## MODIFIED Requirements

### Requirement: The engine gains no knowledge of builders

The expansion engine, cost fold, plan extraction, and code-generation stage SHALL remain entirely free of builder vocabulary: a builder operation SHALL be indistinguishable from a constructor operation at the operation boundary. No engine class SHALL reference a builder, a builder convention, or the `percolate.construction.preference` option.

#### Scenario: The engine treats a builder operation like any other assembly
- **WHEN** the engine asks for the premises of a builder strategy's `Rule`
- **THEN** it answers each member premise exactly as it answers those of `ConstructorCall`, with no builder-specific branch

#### Scenario: No engine source names a builder
- **WHEN** the `processor` module's sources are inspected
- **THEN** no class in the expansion, extraction, or generation stages references a builder type, a builder convention, or `percolate.construction.preference`

### Requirement: Builder assembly gates on a subset of declared children

A builder strategy SHALL offer an operation only when the demand's declared-children name set is a **subset** of the names its convention resolves to single-value setter methods on the builder type. This differs deliberately from `ConstructorCall`, whose gate is set **equality**, because constructor parameters are mandatory while builder setters are optional.

A builder strategy SHALL preserve the empty-declaration bail: when the demand declares no children it SHALL offer nothing, so that the empty set never vacuously satisfies a leaf demand.

#### Scenario: A builder with unused setters still matches
- **WHEN** `Person` declares children `{name, age}` and its builder exposes setters for `name`, `age`, `email`, and `nickname`
- **THEN** the builder strategy offers a rule with member premises for `name` and `age` only
- **AND** no setter call is rendered for `email` or `nickname`

#### Scenario: A declared child with no matching setter declines
- **WHEN** `Person` declares children `{name, nickname}` and its builder exposes a setter for `name` only
- **THEN** the builder strategy offers nothing for that demand

#### Scenario: An empty declaration never assembles
- **WHEN** a demand for a builder-bearing type declares no children
- **THEN** the builder strategy offers nothing, exactly as `ConstructorCall` bails on an empty declaration

### Requirement: Builder codegen renders one wrapped chained expression

A builder strategy's `OperationCodegen` SHALL render a single expression chaining the entry point, one setter call per declared child, and the terminal `build()`. Every chain continuation SHALL carry a JavaPoet `$Z` wrap marker so long generated chains wrap at call boundaries.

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

## ADDED Requirements

### Requirement: Builder assembly is a single n-ary rule

A builder-assembled target SHALL be produced by exactly **one** `Rule` carrying one `member` premise per declared child and rendering one chained output expression. A builder strategy SHALL NOT decompose the builder into separate chained rules for the factory call, the individual setter calls, and the terminal `build()`.

The reason is structural, not stylistic. Totality is enforced only by the member premises of a single rule: an unsatisfied premise makes the plan partial, and `Cost` is the lexicographic vector `(partials, weight)` in which partials dominate absolutely. If each setter were its own rule, omitting one would not be a partial — it would merely be a shorter, cheaper chain — so the cheapest-plan search would silently drop a declared mapping. A `Builder → Builder` step also carries no member identity, so declared children could not be attached to setter steps at all.

#### Scenario: Every declared child becomes a member premise of one rule
- **WHEN** a builder strategy matches a demand for `Person` whose declared children are `{name, age}`
- **THEN** it emits exactly one `Rule` for `Person`
- **AND** that rule carries exactly two premises, `Premise.member("name", …)` and `Premise.member("age", …)`

#### Scenario: A declared child cannot be optimised out of the plan
- **WHEN** the plan for a builder-assembled `Person` with declared children `{name, age}` is extracted
- **AND** no producer exists for `age`
- **THEN** the operation is partial rather than a cheaper complete plan that omits the `age` setter
- **AND** the partial dominates weight in the cost comparison

#### Scenario: No per-setter operation is emitted
- **WHEN** the operations emitted for a builder-assembled demand are inspected
- **THEN** no rule has the builder type as its target
- **AND** no rule represents a single setter call

## REMOVED Requirements

### Requirement: Builder assembly is a single n-ary operation
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "Builder assembly is a single n-ary rule".
