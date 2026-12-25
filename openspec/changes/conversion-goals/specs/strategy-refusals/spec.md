# Spec Delta

## ADDED Requirements

### Requirement: A refusal belongs to a goal and a strategy

A refusal SHALL be recorded for the goal that the strategy was asked for. Its text SHALL be created for the place that the error names, because one goal can have more than one place.

#### Scenario: One goal at two places
- **WHEN** two properties need the same refused conversion
- **THEN** the error names a property of the target and not the goal

## REMOVED Requirements

### Requirement: Refusals SHALL be anchored on the demanded Value
**Reason**: A goal has no location.
**Migration**: See "A refusal belongs to a goal and a strategy".

### Requirement: A type variable MAY carry a bound that refuses a grounding
**Reason**: There are no type variables.
**Migration**: The strategy reads the source and gives a refusal.

## MODIFIED Requirements

### Requirement: A strategy's answer SHALL be three-valued

`ExpansionStrategy.rules` SHALL return `Stream<Answer>`, where an `Answer` is
either a **`Rule`** or a **`Refusal`** (carrying a `Subject` and a text). An
empty stream SHALL continue to mean "this strategy does not apply" and SHALL NOT produce any diagnostic.

A refusal SHALL mean "this demand is mine, and I cannot serve it, because …". A strategy SHALL emit a refusal
only when it recognises the demand as its own; a strategy that does not apply SHALL emit nothing.
Implementations MUST NOT throw on a non-applicable demand, and MUST NOT throw to report a refusal.

`Answer` SHALL be a closed (pseudo-sealed) two-case shape. A refusal is constructed via `Refusal.of(Subject, String)` or
`Refusal.at(Function<Place, Optional<String>>)`.

#### Scenario: A non-applicable strategy stays silent
- **WHEN** `EnumConversion` is handed a demand whose target is not an enum
- **THEN** it returns `Stream.empty()` and no diagnostic is produced for that demand

#### Scenario: An applicable strategy that cannot serve the demand refuses with a reason
- **WHEN** `ConstantValue` is handed a demand whose directive declares `constant = "abc"` and whose target type is `int`
- **THEN** it returns a single `Refusal` whose subject is the `constant` input's subject and whose text names the literal and the target type

#### Scenario: A production is carried by an offer
- **WHEN** `WidenPrimitive` produces an `int → long` widening
- **THEN** it returns a single `Rule`

### Requirement: The nearest refusal explains an unreachable return root

When a return value is unreachable, the realisation renderer SHALL report the refusals of the selected goal
**instead of** the generic "no producer" message. The requirement "Closest-miss is the deepest unsatisfied premise chain"
in `realisation-validation` defines the selection. When no refusal is selected, the generic message SHALL be reported
unchanged.

Refusals recorded on a goal that is reachable, or that no unreachable route from the return value contains, SHALL NOT
be reported. Two refusals against the same `Subject` SHALL both be reported; only byte-identical messages SHALL be
collapsed.

#### Scenario: A refusal replaces the generic message
- **WHEN** a return root is unreachable and the deepest miss carries the only refusal "cannot coerce 'abc' to int"
- **THEN** that message is reported, positioned at the refusal's subject
- **AND** the generic "no plan for …" message is not reported for that root

#### Scenario: A miss with no refusal keeps the generic message
- **WHEN** a return root is unreachable and no refusal is selected
- **THEN** the generic "no plan for … has no producer in the graph" message is reported unchanged

#### Scenario: A refusal on an over-emitted intermediate is not reported
- **WHEN** a strategy refuses a goal that no unreachable route from the return value contains
- **THEN** that refusal produces no diagnostic

#### Scenario: Two distinct refusals against one subject both surface
- **WHEN** two strategies refuse the same `DirectiveInput` with different messages
- **THEN** both messages are reported, each positioned at that input

#### Scenario: Identical refusal text is reported once
- **WHEN** two refusals carry the same subject and byte-identical message text
- **THEN** exactly one diagnostic is reported
