# Spec Delta

## ADDED Requirements

### Requirement: Nullness handling and source accessors are strategies

The default for an absent value, the null-safe mapping and the source accessors SHALL be ordinary `ExpansionStrategy` implementations, registered through the `ServiceLoader`. The first two SHALL answer a produce demand and read only that demand. An accessor SHALL answer a descend demand with one unary Operation for one segment, and SHALL NOT demand a shallower segment again.

#### Scenario: The nullness strategies are service-loadable
- **WHEN** `ServiceLoader.load(ExpansionStrategy.class)` is enumerated
- **THEN** it contains the strategy for defaults and the strategy for the null-safe mapping

#### Scenario: A default accepts a produced value
- **WHEN** no in-scope source has the demanded type, an operation can produce it as `NULLABLE`, and a default is declared
- **THEN** the default consumes the result of that operation

#### Scenario: An accessor descends from an already-landed parent
- **WHEN** the driver descends the `street` segment with the `p.address` `Value` already landed
- **THEN** an accessor strategy emits the `getStreet()` Operation from the landed `address` parent, and demands no parent segment again

### Requirement: The produce demand shows its one declared source

`ProduceDemand` SHALL give the type and the nullness of the one source that the demand can use, or nothing if it has no source. It SHALL NOT give a list, a `Value` or access to the graph. A strategy MAY use it to decide what it offers. The engine SHALL still connect each port.

#### Scenario: A declared path
- **WHEN** a binding has the source `s.u.a`
- **THEN** the demand gives the type and the nullness of the value of that path

#### Scenario: The implicit source of a return value
- **WHEN** a method has one parameter without `@Ambient` and no directive binds its return value
- **THEN** the demand of the return value gives the type and the nullness of that parameter

#### Scenario: No source
- **WHEN** a target has a `constant`, a `defaultValue`, or only nested targets below the return value
- **THEN** the demand gives no source

## MODIFIED Requirements

### Requirement: Demand decision context

The demand context SHALL come in two shapes, matching the two strategy questions. Both SHALL extend a common
`Demand` exposing the `Directive` in effect and a nullness oracle:

- a **produce demand** (`ProduceDemand`, handed to `expand`) additionally exposing: the demanded Value's type
  and nullness; the declared bindings at the current target level (for assembly); its one declared source; and the
  declared target in words, for the text of a refusal. The words SHALL be empty for an intermediate value of a
  conversion, because the author did not declare its type and its nullness.
- a **descend demand** (`DescendDemand`, handed to `descend`) additionally exposing: the concrete **parent
  type** (and nullness) being descended and the single source-path **segment** to resolve. It SHALL NOT pun the
  parent as a "target type": the produced output type is the strategy's answer, not a field of the demand.

The `Directive` a descend demand carries SHALL be the directive of the **binding whose source path is being
walked** — not a per-segment directive. Neither shape SHALL expose a candidate snapshot of in-scope source
Values (the engine sources inputs and grounds type-variable ports by matching), nor the graph, nor any handle to
traverse it.

#### Scenario: Assembly reads the goal spec from the produce demand
- **WHEN** `ConstructorCall` matches a produce demand
- **THEN** it reads the declared-children name set from the demand, not from a group

#### Scenario: A descend demand carries the parent type and segment, not a target pun
- **WHEN** `GetterPathResolver` is handed a descend demand for segment `name` on parent `Person`
- **THEN** it reads `Person` as the parent type and `name` as the segment, and its emitted output type is the
  accessor's return type — the demand carries no `targetType()` standing in for the parent

#### Scenario: An accessor reads the walked binding's directive
- **WHEN** an accessor is handed a descend demand for a segment of the source path declared by a binding
- **THEN** `directive()` returns that binding's directive, identical to the one the binding's produce demand carries

#### Scenario: Neither demand shape exposes candidates
- **WHEN** a strategy inspects its demand
- **THEN** there is no `candidates()` accessor; it cannot enumerate in-scope source Values

#### Scenario: A refusal names the declared target
- **WHEN** a strategy refuses a demand for the slot `name` of the method `map(User)`
- **THEN** the demand gives the words `the target 'name' in map(…)`, and the strategy reads no location and no method

#### Scenario: An intermediate value has no declared target
- **WHEN** a strategy inspects the demand for the `Stream<B>` of a `List<B>` slot
- **THEN** the demand gives no words for the target

## REMOVED Requirements

### Requirement: Nullness crossings and source accessors are strategies
**Reason**: The requirement prescribed the `requireNonNull` crossing and its two forms.
**Migration**: See "Nullness handling and source accessors are strategies". A strategy that produces a nullable result needs no change.
