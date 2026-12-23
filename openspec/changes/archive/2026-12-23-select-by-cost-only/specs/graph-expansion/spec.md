# Spec Delta

## ADDED Requirements

### Requirement: An abstract method does not delegate to its equal in a used type

The engine SHALL refuse a call of a used method as the producer of the return value of an abstract mapper method if both have the same parameter types and return type and the argument is the whole parameter. The refusal SHALL use the one admissibility mechanism (see `demand-constraints`).

#### Scenario: The own body is generated
- **WHEN** a mapper declares an abstract method from `Customer` to `CustomerView` and a used type has a method with the same types
- **THEN** the generated body assembles `CustomerView`

#### Scenario: The own body cannot be generated
- **WHEN** no plan exists for the body of the abstract method
- **THEN** the compilation fails, and percolate does not call the used method instead

## MODIFIED Requirements

### Requirement: The driver fans out per port and dedups Operation specs

The driver SHALL convert each accepted strategy match into one atomic `AddOperation` delta, fanning
out one demand per port, and SHALL deduplicate structurally identical Operation specs by signature
(`label`, call target, produced output type, weight, and port `name:type:nullness` tuples) per demand before landing them. Two Operations of one `Value` with the same signature and the same bound sources SHALL be one Operation in the graph.

#### Scenario: Identical specs collapse
- **WHEN** two strategies emit structurally identical Operation specs for one demand
- **THEN** only one Operation is added to the graph

#### Scenario: Two receivers are two Operations
- **WHEN** the mapper and a used type each have a method with the same name and the same types
- **THEN** the graph contains one Operation for each of them

#### Scenario: One accessor is landed again
- **WHEN** two bindings read the same source path
- **THEN** the graph contains one accessor Operation for that path, and no ambiguity is reported

### Requirement: Grounding enumerates source types in a stable order

Grounding-by-match SHALL use only the type of the source that the binding of the demand declares, or the type of the implicit source for a return value. A demand without a source SHALL ground nothing. The projections of this source SHALL follow in a stable order. The extracted plan SHALL be identical in each compilation.

#### Scenario: The same input is compiled again
- **WHEN** a mapper with a container conversion is compiled two times
- **THEN** the generated code is identical

#### Scenario: An inherited input is not a template source
- **WHEN** a mapper declares `List<String> list(List<UUID> ids, @Ambient List<String> other)` and a conversion from `UUID` to `String`
- **THEN** the generated method maps `ids`

#### Scenario: A source of a different binding is not a template source
- **WHEN** a mapper maps `List<UUID> a` to the target `x` and `List<Long> b` to the target `y`, and both targets are lists of `String`
- **THEN** the expansion of `x` uses only the type of `a`

#### Scenario: Unrelated containers do not extend the graph
- **WHEN** a mapper has several container parameters and each conversion can produce a type that a different conversion accepts
- **THEN** the expansion ends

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
- **THEN** both materialise a `Value` at that declaration's location; a same-scope match dedups to the identical `Value`, while the child scope's match is its own `Value` at that location — a `Dep` edge never crosses a scope boundary, so the same declaration cannot back a single `Value` shared across scopes
