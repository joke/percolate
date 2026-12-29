# Spec Delta

## MODIFIED Requirements

### Requirement: MethodCallBridge SHALL emit named premises beside its mapped premises

The `Rule` that `MethodCallBridge` emits SHALL carry one premise per declared parameter, in **declaration order**.
Each `@Ambient` parameter SHALL be a `Premise.named` that carries the binding name of the parameter. For a call that
gets the source, the one parameter without `@Ambient` SHALL be a `Premise.from`. For a goal with named arguments
(`using` without a `source`), each parameter without `@Ambient` SHALL be a `Premise.input`.

The strategy SHALL remain myopic: it SHALL state the type and the binding name and SHALL NOT resolve the
binding, or consult the ambient inputs of the method.

Rendering SHALL emit arguments **positionally in declaration order**. `renderCodegen` SHALL NOT assume a
single input.

#### Scenario: A conversion method with one ambient emits two premises

- **WHEN** `MethodCallBridge` builds a rule for
  `default Price mapPrice(Integer taxFactor, @Ambient Order order)`
- **THEN** the rule carries two premises in declaration order
- **AND** the `taxFactor` premise is a `from` premise
- **AND** the `order` premise is a `named` premise with binding name `"order"`

#### Scenario: Ambient arguments render in declaration order

- **WHEN** the above rule renders
- **THEN** the emitted call is `mapPrice(<taxFactor expression>, order)` with the arguments in declaration
  order
- **AND** the rendering reads each argument by the name of its premise

#### Scenario: An ambient-first signature still renders in declaration order

- **WHEN** a candidate declares its ambient parameter first, e.g.
  `default Price mapPrice(@Ambient Order order, Integer taxFactor)`
- **THEN** the emitted call is `mapPrice(order, <taxFactor expression>)`

#### Scenario: The bridge does not resolve the binding itself

- **WHEN** the source of `MethodCallBridge` is reviewed
- **THEN** it contains no lookup of an ambient input; it only states the type and the binding name

#### Scenario: A call by name with one ambient emits an input premise for each other parameter

- **WHEN** `MethodCallBridge` builds a rule for `default Price mapPrice(Integer factor, Integer discount, @Ambient Order order)`
  and a goal with named arguments
- **THEN** the rule carries three premises in declaration order
- **AND** the `factor` and `discount` premises are `input` premises
- **AND** the `order` premise is a `named` premise with binding name `"order"`
