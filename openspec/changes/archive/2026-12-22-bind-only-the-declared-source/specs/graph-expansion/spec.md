# Spec Delta

## ADDED Requirements

### Requirement: A demand draws only on its declared supply

A `BY_TYPE` port SHALL match only the supply of its demand. A target with a declared source path SHALL use only the source of that path. A return value or a container element without a declared path SHALL use only the inputs of its scope. Each other target SHALL use no source. Cost and order SHALL NOT select a source outside this supply.

#### Scenario: A sibling source has the demanded type
- **WHEN** `a` is bound to a `String` source, `b` is bound to a source of type `A`, and a conversion from `A` to `String` exists
- **THEN** `b` gets the converted value of its own source, in each order of the targets

#### Scenario: No conversion exists for the declared source
- **WHEN** the declared source of a target has no conversion to the target type, and a sibling source has that type
- **THEN** the compilation fails with an error for this target

#### Scenario: Another parameter has the demanded type
- **WHEN** a target is bound to a path of one parameter, and another parameter has the target type
- **THEN** the target does not use the other parameter

#### Scenario: A constant next to a source of the same type
- **WHEN** a target declares a `constant` and a sibling source has the target type
- **THEN** the target gets the constant

#### Scenario: A nested target is assembled
- **WHEN** a binding declares the target `b.v`, and a sibling source has the type of `b`
- **THEN** `b` is assembled from its declared children

## MODIFIED Requirements

### Requirement: Forward target-bound descent walks a directive path

A directive source path SHALL be materialised by **forward, target-bound descent**: when a directive-bound
target is resolved, the driver walks the named path from its scope-input root toward its leaf, and at each
segment dispatches the accessor (`descend`) strategy set for that one segment against the **concrete parent
type read off the `Value` already landed for the previous segment**. The driver SHALL own the walk (segment
sequencing, landing each accessor through the `Applier`, advancing along the path); the per-segment accessor
decision SHALL remain a myopic strategy. A segment's parent type SHALL NEVER be predicted by a separate forward
typing pass or any second strategy dispatch — it is always a lookup off the landed parent `Value`.

When several accessors match one `(parentType, segment)`, the driver SHALL **over-emit** them all into the
deduped child `Value` and let plan extraction prune by weight; it SHALL NOT select one by
`findFirst`/registration order.

The walk SHALL run before the target's port binds, so each directive's leaf is an in-scope source the target
binds to. A directive-bound target SHALL bind only the leaf descended for **its own** source path, and never a
same-typed sibling source (see "A demand draws only on its declared supply").

#### Scenario: Each segment reads its parent type off the landed Value
- **WHEN** descending `p.address.street`
- **THEN** `getStreet()` is dispatched against the type of the landed `SourceLocation[p, address]` `Value`, not
  against a separately predicted type, and the accessor for `address` is landed before the accessor for `street`

#### Scenario: An ambiguous segment resolves by cost, not registration order
- **WHEN** a segment `x` is realisable both as `getX()` (weight `STEP_GETTER`) and as a public field `x` (weight
  `STEP_FIELD`)
- **THEN** both accessor Operations are over-emitted into the same child `Value` and plan extraction selects
  `getX()` by weight — never the first match in `ServiceLoader` order

#### Scenario: Directive-preference routes each target to its own descended leaf
- **WHEN** two directives bind the same target type from different paths `a.foo` and `a.bar`
- **THEN** each target binds to the leaf descended for its own source path, not to whichever same-typed source
  has the lower id

### Requirement: Scopes declare base-case inputs uniformly

Each `Scope` SHALL declare its base-case inputs as a lazy sequence of input declarations, where an
input declaration is a scope-relative `(Location, type, nullness)` — an `AddValue` lacking only its
scope — plus a **name** and a **visibility** (`LOCAL` or `INHERITED`). A `MethodScope` SHALL declare one per
method parameter (a single-segment `SourceLocation`, named after the parameter); a `ChildScope` SHALL declare
its single element input (an `ElementLocation` with the element-in type/nullness); the mapper-root scope SHALL
declare none. There SHALL be exactly **one** declaration type and one declaration stream per scope.

An input declaration SHALL carry its nullness already resolved. `Scope` SHALL NOT accept a nullness-resolving
callback, and SHALL be plain data.

Source-binding and grounding-by-match SHALL consume this declaration **uniformly**, with no
`instanceof` test on the scope kind:

- the in-scope source **types** offered to grounding SHALL include the declared input types, available
  **without** materialising any `Value`;
- a `BY_TYPE` port of a demand that draws on the scope inputs (see "A demand draws only on its declared supply"),
  whose `(type, nullness)` matches a declaration of the **scope's own** declarations, SHALL be fed by materialising that declaration as a `LEAF` source `Value` on demand, idempotent through the `Value`
  dedup index. Visibility SHALL NOT widen type matching: an ancestor scope's `INHERITED` declaration is **not**
  a `BY_TYPE` candidate in a descendant scope;
- a `BY_NAME` port SHALL be fed by the declaration of that name in the scope's own declarations, or failing
  that in the nearest ancestor scope declaring it `INHERITED`, materialised at that declaration's own location
  so both access paths yield the identical `Value`.

The single intentional exception is the self-call rule, which is method-scope-only **by meaning** (a
named self-call) and remains so — see "A method never calls itself on its own whole parameter".

#### Scenario: Grounding sees a declared input type without materialising it

- **WHEN** grounding-by-match gathers the in-scope source types for a type-variable port in a scope
- **THEN** the scope's declared input types are included even when no corresponding `Value` has yet been materialised

#### Scenario: A matched input declaration is materialised on demand

- **WHEN** a demand draws on the scope inputs, a `BY_TYPE` port's `(type, nullness)` matches a scope input declaration and no in-scope source `Value` yet exists
- **THEN** the declaration is materialised as a `LEAF` source `Value` in that scope
- **AND** a second match for the same declaration returns the same `Value` (dedup-idempotent)

#### Scenario: Input sourcing does not branch on scope kind

- **WHEN** the driver sources a port's input in a method scope versus in a child (element) scope
- **THEN** the same declaration-driven path is taken for both, with no `instanceof MethodScope` branch in source-binding, grounding, or accessor-root typing

#### Scenario: An inherited declaration is not a type-match candidate in a descendant

- **WHEN** a child (element) scope sources a `BY_TYPE` port whose type matches an ancestor method scope's `INHERITED` declaration
- **THEN** the ancestor's declaration is not offered, and the port is sourced or missed using only the child scope's own declarations

#### Scenario: One declaration backs both access paths, at the requesting scope

- **WHEN** a parameter declared `INHERITED` is reached once by a `BY_TYPE` port in its own scope and once by a `BY_NAME` port from a child scope
- **THEN** both materialise a `Value` at that declaration's location; a same-scope match dedups to the identical `Value`, while the child scope's match is its own `Value` at that location — a `Dep` edge never crosses a scope boundary, so the same declaration cannot back a single `Value` shared across scopes

### Requirement: A port is a demand; matchmaking is not the driver's job

Binding an Operation's port SHALL be a dispatch on the port's **declared axes** (see the expansion-strategy-spi requirement "Port declares an explicit sourcing mode"), never a reconstruction of the port's intent from a name-match or a boolean:

- `SUBTARGET` — the distinct third case: the driver mints a `FREE` demand for a child `Value` at the child location (the parent target path extended by the port name) and enqueues it.
- otherwise the **selector** decides what is looked for — `BY_TYPE` a matching in-scope source `Value`, `BY_NAME` the scope input published under the port's binding name (searching the requesting scope's own declarations, then the nearest ancestor's inherited ones) — and the **on-miss** rule decides what happens when nothing is found: `DECLINE` (the Operation does not apply; the port is never minted), `MINT` (a fresh `FREE` intermediate of the port's type and nullness is minted at the output location and enqueued), or `REQUIRE` (the candidate is refused and the engine records a reason in port vocabulary).

The driver SHALL NOT perform candidate-match-or-synthesize matchmaking, and SHALL NOT reconstruct a port's mode by matching the port name against the demand's declared-children set — that set gates assembly **in the demand** (see "Assembly is gated by the declared-bindings goal spec") and SHALL NOT participate in the engine's binding path. The in-scope sources that a `BY_TYPE` port can match are those of the demand's declared supply (see "A demand draws only on its declared supply"): a same-typed sibling is never a candidate. A port that no in-scope source and no strategy can produce remains unreachable by exhaustion (its Operation unreachable) — there is no special "no candidate ⇒ only a zero-port producer" guard, because "unsatisfied = no producer" already yields it.

#### Scenario: Binding dispatches on the declared axes
- **WHEN** the driver binds a `SUBTARGET` port, or a port whose selector and on-miss rule are `BY_TYPE`/`DECLINE`, `BY_TYPE`/`MINT` or `BY_NAME`/`REQUIRE`
- **THEN** it respectively mints a child-target demand, binds-or-declines an in-scope source, binds-an-in-scope-source-else-mints-an-intermediate, or resolves the binding name and refuses the candidate when it cannot — chosen by the declared axes, not by a name-match

#### Scenario: The declared-children set does not participate in binding
- **WHEN** the driver binds an Operation's ports
- **THEN** it consults each port's declared axes, not whether the port name is in the demand's declared-children set; that set is read only by assembly strategies gating in the demand

#### Scenario: A directive-pinned source is preferred over a same-typed sibling
- **WHEN** a port could bind either the leaf descended for its target's own directive source path or a same-typed sibling source
- **THEN** the driver binds the directive-pinned leaf

#### Scenario: An unsatisfiable port starves without a special guard
- **WHEN** a conversion Operation declares an input port whose type no in-scope source value or further strategy produces
- **THEN** the port Value acquires no producer and the conversion Operation is unreachable, with no driver-side guard consulted
