# Spec Delta

## MODIFIED Requirements

### Requirement: A method never calls itself on its own whole parameter

The engine SHALL refuse to land a self-call operation whose argument port binds to the calling method's **own parameter-root `Value`** — the whole, unchanged parameter (`this.m(src)`), which is always degenerate (runtime infinite recursion). It SHALL also refuse a self-call whose argument port binds to an **intermediate** value of a demand that draws on the whole parameter — a demand with no source path, or with a path that is only the parameter name — because such an argument rebuilds the parameter (`this.m(List.of(a))`) and does not shrink. An element scope SHALL inherit the supply of the demand that owns it. A self-call on a **strict sub-part** of the parameter (an accessor result such as `src.getNext()`, or a container element) SHALL remain available, because structural recursion over a shrinking input terminates. The decision SHALL be made **per binding** at land time, not per scope or per site: at one target site the engine over-emits both bindings and the degenerate one is *strictly cheaper* (the parameter-root costs nothing, an accessor costs `ACCESS`), so over-emit + cost-prune alone cannot choose correctly — the binding must be refused outright.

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
- **WHEN** a method maps `List<Optional<A>>` to `List<B>` and a conversion from `A` to `B` exists
- **THEN** the generated code uses the conversion and contains no self-call

#### Scenario: An unwrapped sub-part is accepted
- **WHEN** a target is bound to an accessor path that gives an `Optional` of the parameter type
- **THEN** the self-call on the unwrapped value lands

#### Scenario: An ambient argument does not cause a refusal
- **WHEN** a method with an `@Ambient` parameter calls itself on an accessor result and passes the ambient value on
- **THEN** the self-call lands
