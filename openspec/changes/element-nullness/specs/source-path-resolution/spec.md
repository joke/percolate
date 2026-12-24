# Spec Delta

## MODIFIED Requirements

### Requirement: Path resolvers emit accessor Operations per segment

Source-path descent SHALL be a **forward, target-bound** walk driven by the driver (see `graph-expansion`
"Forward target-bound descent walks a directive path"): the driver walks the named path root→leaf and at each
segment dispatches the accessor (`descend`) strategy set (getter / method / field), which emits one unary
accessor `Operation` producing that segment's `Value` from its parent's. Each parent segment's accessor SHALL be
landed **before** its child segment's, and the child's accessor SHALL be dispatched against the parent type
**read off the parent `Value` just landed** — never a separately predicted type. There SHALL be no backward
parent re-demand, no eager whole-path materialisation, no descent-private strategy dispatch or typing memo, and
**no forward typing helper**: a segment's type falls out of landing its accessor. Resolver matching rules,
accessibility checks, and weights carry over unchanged. When several resolvers match one segment, the driver
SHALL over-emit them all and plan extraction SHALL prune by the cost of the complete plan — never
`findFirst`/registration order. Resolvers with different types SHALL give different `Value`s, and the walk SHALL
continue from each of them.

#### Scenario: Two-segment path yields two accessor Operations, landed parent-first
- **WHEN** the binding's source path is `address.street` from parameter `p`
- **THEN** the supply chain is `p → [getAddress()] → (address) → [getStreet()] → (street)` with each accessor an
  Operation carrying its resolver's weight
- **AND** `getAddress()` is landed before `getStreet()`, and `getStreet()` is dispatched against the concrete
  type of the landed `address` `Value` — not a predicted type, and not via any `resolveAccessor` helper or typing
  memo

#### Scenario: An ambiguous segment prefers the getter by cost
- **WHEN** a segment `name` matches both `getName()` and a public field `name` with the same type and nullness
- **THEN** both accessor Operations are over-emitted and plan extraction selects `getName()` by its lower
  `STEP_GETTER` weight, independent of `ServiceLoader` order

#### Scenario: Accessors with different types
- **WHEN** a segment `x` matches `String getX()` and a public field `int x`
- **THEN** both values are possible sources of the target, and a target `int` uses the field
