# Spec Delta

## MODIFIED Requirements

### Requirement: Ambient bindings SHALL be keyed by name with the type verified

A named scope input SHALL be resolved by **name**, and the resolved binding's type SHALL be verified
with the relation that decides if a value can be used (see `graph-expansion`), including its nullness. The name SHALL NOT encode the type, and the type SHALL NOT
participate in selecting which binding is resolved.

Resolution SHALL search the requesting scope's own declarations first, then the nearest ancestor scope
declaring the name with inherited visibility. A name that resolves to nothing, and a name that resolves to a
binding whose type does not verify, SHALL both refuse the candidate with an engine-worded reason (see
`graph-expansion`).

#### Scenario: A binding is selected by name, not type
- **WHEN** two named inputs of the same type are published under different names
- **THEN** a `BY_NAME` port resolves the one matching its binding name

#### Scenario: A type mismatch refuses the candidate
- **WHEN** a `BY_NAME` port declares a type to which the resolved binding's type is not assignable
- **THEN** the candidate is refused with a message naming both types

#### Scenario: Resolution walks to the nearest ancestor
- **WHEN** a child scope requests a name its own declarations do not publish
- **THEN** the nearest ancestor scope declaring that name with inherited visibility supplies the binding

#### Scenario: A matching key with a compatible type binds

- **WHEN** `map(Customer c, @Ambient Person simon)` reaches a method declaring `@Ambient Person simon`
- **THEN** the port is bound from the `"simon"` binding

#### Scenario: A renamed consumer parameter binds through an explicit key

- **WHEN** `map(Customer c, @Ambient Person simon)` reaches a method declaring `@Ambient("simon") Person p`
- **THEN** the port is bound from the `"simon"` binding and the generated argument is `simon`

#### Scenario: A same-name type mismatch is a refusal, not a non-match

- **WHEN** `map(Customer c, @Ambient Person simon)` reaches
  `default Address mapAddress(CustomerAddress a, @Ambient Customer simon)`
- **THEN** the candidate is refused with a reason naming the binding name `simon`, the resolved type `Person`,
  and the requested type `Customer`, positioned at the spec's call target
- **AND** the refusal is rendered by the realisation renderer rather than being reported during expansion
- **AND** `mapAddress` is NOT silently treated as inapplicable

#### Scenario: Two same-typed ambients are distinguished by key

- **WHEN** a mapper declares `Diff map(@Ambient Person simon, @Ambient Person alice)`
- **THEN** both bindings are published, under keys `"simon"` and `"alice"` respectively, and neither shadows
  the other

#### Scenario: A nullable ambient value for a non-null parameter
- **WHEN** `map(Customer c, @Ambient @Nullable Person simon)` reaches a method declaring a non-null `@Ambient Person simon`
- **THEN** the candidate is refused with a message that states that the value can be `null`

#### Scenario: A nullable element of an ambient list
- **WHEN** an `@Ambient List<@Nullable String> names` reaches a method declaring `@Ambient List<String> names`
- **THEN** the candidate is refused with a message naming both types
