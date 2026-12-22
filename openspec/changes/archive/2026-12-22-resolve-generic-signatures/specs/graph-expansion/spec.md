# Spec Delta

## MODIFIED Requirements

### Requirement: A method never calls itself on its own whole parameter

The engine SHALL refuse to land a self-call operation whose argument port binds to the calling method's **own parameter-root `Value`** — the whole, unchanged parameter (`this.m(src)`), which is always degenerate (runtime infinite recursion). A self-call on a **strict sub-part** of the parameter (an accessor result such as `src.getNext()`, or a container element) SHALL remain available, because structural recursion over a shrinking input terminates. The decision SHALL be made **per binding** at land time, not per scope or per site: at one target site the engine over-emits both bindings and the degenerate one is *strictly cheaper* (the parameter-root costs nothing, an accessor costs `ACCESS`), so over-emit + cost-prune alone cannot choose correctly — the binding must be refused outright.

The refusal SHALL be expressed through the engine's single admissibility mechanism (see `demand-constraints`), not through a bespoke guard collaborator, so that the engine has exactly one way to refuse a candidate.

The engine SHALL recognise a self-call structurally by comparing the operation's **call target** (carried on its `OperationSpec`, see `expansion-strategy-spi`) against the current `MethodScope`'s method, matched by signature (name + resolved parameter types); it SHALL NOT infer identity from the spec's `label`. The refusal SHALL apply only when the receiver of the call target is the mapper itself, the call target is the scope's own method **and** the bound argument is that scope's parameter-root `Value`; it SHALL NOT apply to a container's per-element transform (a separate child scope), and delegation to a *different* method returning the same type SHALL remain available. There SHALL be no change to the `CallableMethods` / `ResolveCtx` SPI and no loss of strategy myopia.

#### Scenario: A container-return method does not self-bridge
- **WHEN** a method returning a container over a mapped element type is expanded and its own signature appears among the callable candidates
- **THEN** the degenerate self-call binding on the whole parameter is refused and no such operation is landed

#### Scenario: Structural recursion on a sub-part remains available
- **WHEN** a method calls itself on an accessor result or a container element
- **THEN** the operation lands, because the bound argument is not the scope's parameter-root `Value`

#### Scenario: The refusal uses the one admissibility mechanism
- **WHEN** the expansion collaborators are inspected
- **THEN** the self-call rule is expressed as a constraint applied where every other candidate refusal is applied, and no separate guard class exists

#### Scenario: A call on a different receiver is not a self-call
- **WHEN** an operation calls a method with the same signature as the enclosing method, but on a receiver that is not the mapper itself
- **THEN** the self-call rule does not refuse the operation

#### Scenario: An inherited generic method does not call itself
- **WHEN** a mapper inherits its only abstract method from a generic base type and no other producer exists
- **THEN** the self-call on the whole parameter is refused
