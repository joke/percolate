# Spec Delta

## ADDED Requirements

### Requirement: Operations on the same element share its scope

If more than one operation needs a result for the same element of a source at the same target, they SHALL use the same element scope. Each operation SHALL demand its own result in that scope, and equal demands SHALL be expanded one time. Two targets that read the same source SHALL have separate scopes.

#### Scenario: The growth does not multiply with the nesting
- **WHEN** a mapper converts three nested lists of `String` to three nested lists of `Integer`
- **THEN** the number of operations is less than three times the number for two nested lists

#### Scenario: Two targets keep their names
- **WHEN** the targets `xs` and `ys` read lists with the same element type, and a conversion of the elements has a nullable result
- **THEN** each error names its own target

#### Scenario: Two targets keep their sources
- **WHEN** one target reads the whole parameter and a second target reads a part of it, both with the same element type
- **THEN** the rule for self-calls refuses the call for the first target only

## MODIFIED Requirements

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

- the source **type** offered to grounding SHALL be the type of the declaration that is the implicit source of the scope,
  available **without** materialising any `Value` (see "Grounding enumerates source types in a stable order");
- a `BY_TYPE` port of a demand that draws on the implicit source of its scope (see "A single mapped input is the
  implicit source of a return value") SHALL be fed by that declaration if its `(type, nullness)` fits. The
  declaration SHALL be materialised as a `LEAF` source `Value` on demand, idempotent through the `Value`
  dedup index. An `INHERITED` declaration SHALL NOT be a `BY_TYPE` candidate, neither in its own scope nor in a
  descendant scope;
- a `BY_NAME` port SHALL be fed by the declaration of that name in the scope's own declarations, or failing
  that in the nearest ancestor scope declaring it `INHERITED`, materialised at that declaration's own location.

The single intentional exception is the self-call rule, which is method-scope-only **by meaning** (a
named self-call) and remains so — see "A method never calls itself on its own whole parameter".

#### Scenario: Grounding sees a declared input type without materialising it

- **WHEN** grounding-by-match gathers the source type for a type-variable port of a return value
- **THEN** the type of the implicit source is included even when no corresponding `Value` has yet been materialised

#### Scenario: A matched input declaration is materialised on demand

- **WHEN** a demand draws on the implicit source of its scope, a `BY_TYPE` port fits that declaration and no in-scope source `Value` yet exists
- **THEN** the declaration is materialised as a `LEAF` source `Value` in that scope
- **AND** a second match for the same declaration returns the same `Value` (dedup-idempotent)

#### Scenario: Input sourcing does not branch on scope kind

- **WHEN** the driver sources a port's input in a method scope versus in a child (element) scope
- **THEN** the same declaration-driven path is taken for both, with no `instanceof MethodScope` branch in source-binding, grounding, or accessor-root typing

#### Scenario: An inherited declaration is not a type-match candidate in a descendant

- **WHEN** a child (element) scope sources a `BY_TYPE` port whose type matches an ancestor method scope's `INHERITED` declaration
- **THEN** the ancestor's declaration is not offered, and the port is sourced or missed using only the child scope's own declarations

#### Scenario: One declaration backs both access paths, at the requesting scope

- **WHEN** a parameter declared `INHERITED` is reached once by a declared source path in its own scope and once by a `BY_NAME` port from a child scope
- **THEN** both materialise a `Value` at that declaration's location; a same-scope match dedups to the identical `Value`, while the child scope's match is its own `Value` at that location — a port is fed only from its own scope, so the same declaration cannot back a single `Value` shared across scopes

### Requirement: A method never calls itself on its own whole parameter

The engine SHALL refuse to land a self-call operation whose argument port binds to the calling method's **own parameter-root `Value`** — the whole, unchanged parameter (`this.m(src)`), which is always degenerate (runtime infinite recursion). It SHALL also refuse a self-call whose argument port binds to an **intermediate** value of a demand that draws on the whole parameter — a demand with no source path, or with a path that is only the parameter name — because such an argument rebuilds the parameter (`this.m(List.of(a))`) and does not shrink. An element scope SHALL inherit the supply of the target that it belongs to. A self-call on a **strict sub-part** of the parameter (an accessor result such as `src.getNext()`, or a container element) SHALL remain available, because structural recursion over a shrinking input terminates. The decision SHALL be made **per binding** at land time, not per scope or per site: at one target site the engine over-emits both bindings and the degenerate one is *strictly cheaper* (the parameter-root costs nothing, an accessor costs `ACCESS`), so over-emit + cost-prune alone cannot choose correctly — the binding must be refused outright.

The refusal SHALL be expressed through the engine's single admissibility mechanism (see `demand-constraints`), not through a bespoke guard collaborator, so that the engine has exactly one way to refuse a candidate.

The engine SHALL recognise a self-call structurally by comparing the operation's **call target** (carried on its `OperationSpec`, see `expansion-strategy-spi`) against the current `MethodScope`'s method, matched by signature (name + resolved parameter types); it SHALL NOT infer identity from the spec's `label`. The refusal SHALL apply only when the receiver of the call target is the mapper itself, the call target is the scope's own method **and** the bound argument is that scope's parameter-root `Value` or such an intermediate; it SHALL NOT apply to an argument that is the container element itself, nor to an argument of a demand whose source path contains an accessor. A `BY_NAME` argument SHALL NOT take part in the decision. Delegation to a *different* method returning the same type SHALL remain available. There SHALL be no change to the `CallableMethods` / `ResolveCtx` SPI and no loss of strategy myopia.

#### Scenario: A container-return method does not self-bridge
- **WHEN** a method returning a container over a mapped element type is expanded and its own signature appears among the callable candidates
- **THEN** the degenerate self-call binding on the whole parameter is refused and no such operation is landed

#### Scenario: Structural recursion on a sub-part remains available
- **WHEN** a method calls itself on an accessor result or a container element
- **THEN** the operation lands, because the bound argument is neither the scope's parameter-root `Value` nor an intermediate rebuilt from it

#### Scenario: The refusal uses the one admissibility mechanism
- **WHEN** the expansion collaborators are inspected
- **THEN** the self-call rule is expressed as a constraint applied where every other candidate refusal is applied, and no separate guard class exists

#### Scenario: A call on a different receiver is not a self-call
- **WHEN** an operation calls a method with the same signature as the enclosing method, but on a receiver that is not the mapper itself
- **THEN** the self-call rule does not refuse the operation

#### Scenario: An inherited generic method does not call itself
- **WHEN** a mapper inherits its only abstract method from a generic base type and no other producer exists
- **THEN** the self-call on the whole parameter is refused

#### Scenario: A rebuilt container is refused
- **WHEN** a method maps `List<A>` to `List<B>` and no conversion from `A` to `B` exists
- **THEN** the self-call on a new list around the element is refused, and the compilation fails

#### Scenario: A valid plan wins over the refused self-call
- **WHEN** a method maps `List<Optional<A>>` to `List<@Nullable B>` and a conversion from `A` to `B` exists
- **THEN** the generated code uses the conversion and contains no self-call

#### Scenario: An unwrapped sub-part is accepted
- **WHEN** a target is bound to an accessor path that gives an `Optional` of the parameter type
- **THEN** the self-call on the unwrapped value lands

#### Scenario: An ambient argument does not cause a refusal
- **WHEN** a method with an `@Ambient` parameter calls itself on an accessor result and passes the ambient value on
- **THEN** the self-call lands
