# Spec Delta

## ADDED Requirements

### Requirement: A single mapped input is the implicit source of a return value

If a return value or a container element has no directive that binds it, its implicit source SHALL be the only `LOCAL` input of its scope. If the scope has no `LOCAL` input or more than one, there SHALL be no implicit source. An `INHERITED` input SHALL NOT be an implicit source and SHALL NOT be counted. Type, cost and order SHALL NOT have an effect on this rule.

#### Scenario: One parameter
- **WHEN** a mapper declares `List<String> list(List<UUID> ids)` and a conversion from `UUID` to `String`
- **THEN** the generated method maps `ids`

#### Scenario: One parameter with the type of the return value
- **WHEN** a mapper declares `String text(String something)`
- **THEN** the generated method returns `something`

#### Scenario: An inherited input is not counted
- **WHEN** a mapper declares `String text(UUID id, @Ambient String prefix)` and a conversion from `UUID` to `String`
- **THEN** the generated method converts `id`

#### Scenario: An inherited input is not a source
- **WHEN** a mapper declares `String text(UUID id, @Ambient String prefix)` and no conversion from `UUID` to `String` exists
- **THEN** the compilation fails

#### Scenario: Two mapped parameters
- **WHEN** a mapper declares `String text(UUID id, String other)` without a directive
- **THEN** the compilation fails, and `other` is not used although it has the type of the return value

#### Scenario: A named source
- **WHEN** the same method declares `@Map(source = "id")` and a conversion from `UUID` to `String` exists
- **THEN** the generated method converts `id`

#### Scenario: A constant return value has no source
- **WHEN** a mapper declares `@Map(constant = "x") String text(String something)`
- **THEN** the generated method returns the constant, and `something` is not a source

#### Scenario: An identity method is not a detour
- **WHEN** a mapper declares `String text(String something)`, and a different method maps a `String` property to a `String` property
- **THEN** the property is assigned directly, because a call costs more

### Requirement: Grounding enumerates source types in a stable order

The in-scope source types that grounding-by-match uses SHALL be the types of the `LOCAL` inputs in declaration order, then the types of the discovered sources in a stable order. The extracted plan SHALL be identical in each compilation.

#### Scenario: The same input is compiled again
- **WHEN** a mapper with a container conversion is compiled two times
- **THEN** the generated code is identical

#### Scenario: An inherited input is not a template source
- **WHEN** a mapper declares `List<String> list(List<UUID> ids, @Ambient List<String> other)` and a conversion from `UUID` to `String`
- **THEN** the generated method maps `ids`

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

- the in-scope source **types** offered to grounding SHALL include the types of the declared `LOCAL` inputs, available
  **without** materialising any `Value`;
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

- **WHEN** grounding-by-match gathers the in-scope source types for a type-variable port in a scope
- **THEN** the types of the scope's `LOCAL` inputs are included even when no corresponding `Value` has yet been materialised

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

### Requirement: No silent sourcing — supply is directive-rooted only

Producer chains SHALL originate only from **declaration-rooted** supply — supply the developer wrote down.
There are exactly four declared origins:

1. source-path descent driven by a binding's `@Map` source path;
2. constants;
3. an **ambient binding** declared by an `@Ambient` parameter (see `ambient-parameters`);
4. the **implicit source** of a return value or a container element, which is the only mapped input of its scope
   (see "A single mapped input is the implicit source of a return value").

Conversions over existing supply compose on top of these. There SHALL be no rule that invents supply for a
port no declaration feeds; such a port's Value remains unreachable by exhaustion (infinite extraction cost),
making its Operation unreachable.

An ambient binding is a declared origin precisely because `@Ambient` is written in the mapper signature. This
requirement SHALL NOT be read as licence to source a port from whatever happens to be in scope: binding a
call's arguments by matching the callee's parameter **names** against the enclosing method's parameters, or
by matching their **types** against in-scope values, is supply the developer did not write down and SHALL NOT
be introduced.

#### Scenario: Undeclared constructor parameter starves
- **WHEN** a constructor declares a port `country` and no directive declares a `country` binding
- **THEN** the port Value acquires no producers and the constructor Operation is unreachable

#### Scenario: An ambient binding is a declared origin
- **WHEN** a conversion method's `@Ambient Order order` port is fed from the enclosing scope's ambient binding
- **THEN** the supply is declaration-rooted, because `@Ambient` is declared in the mapper signature

#### Scenario: Name- or type-matched argument sourcing is not introduced
- **WHEN** a callable method declares a parameter that is neither directive-fed nor `@Ambient`
- **THEN** its port is NOT bound by matching the parameter's name or type against in-scope values

### Requirement: A demand draws only on its declared supply

A `BY_TYPE` port SHALL match only the supply of its demand. A target with a declared source path SHALL use only the source of that path. A return value or a container element that no directive binds SHALL use only the implicit source of its scope. Each other target SHALL use no source. Cost and order SHALL NOT select a source outside this supply.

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

## REMOVED Requirements

### Requirement: Type-matched source selection SHALL be deterministic
**Reason**: The engine no longer selects an input by its type, so no order of inputs is necessary. The part about grounding continues in "Grounding enumerates source types in a stable order".
**Migration**: Name the source of the return value with `@Map(source = "…")`.
