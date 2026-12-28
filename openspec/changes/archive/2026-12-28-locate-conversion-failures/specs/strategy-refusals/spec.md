# Spec Delta

## ADDED Requirements

### Requirement: A strategy can say why it offers no route

A strategy SHALL be able to answer a goal with a `Decline`: the name of its route, the reason why it offers nothing, and possibly the correction that would give the route. A decline SHALL NOT be an error by itself, and SHALL NOT replace the reason of a refusal.

#### Scenario: A decline with a correction
- **WHEN** no method takes a `String` and returns `Money`
- **THEN** the method call strategy declines, and the correction names a method of this form

#### Scenario: A decline for a reached goal
- **WHEN** a strategy declines a goal that a different rule reaches
- **THEN** no diagnostic is produced for it

### Requirement: A reason and a correction are separate

A refusal and a decline SHALL give the reason and the correction as separate values, so that the report can put each one at its place.

#### Scenario: A constant that cannot be converted
- **WHEN** a constant cannot be converted to the type of its target
- **THEN** the report shows the reason and, if there is one, the correction on a line of its own

## MODIFIED Requirements

### Requirement: A strategy's answer SHALL be three-valued

`ExpansionStrategy.rules` SHALL return `Stream<Answer>`, where an `Answer` is
a **`Rule`**, a **`Refusal`** (carrying a `Subject`, a reason and possibly a correction) or a **`Decline`** (see "A strategy can say why it offers no route"). An
empty stream SHALL continue to mean "this strategy does not apply" and SHALL NOT produce any diagnostic.

A refusal SHALL mean "this demand is mine, and I cannot serve it, because …". A strategy SHALL emit a refusal
only when it recognises the demand as its own; a strategy that does not apply SHALL emit nothing.
Implementations MUST NOT throw on a non-applicable demand, and MUST NOT throw to report a refusal.

`Answer` SHALL be a closed (pseudo-sealed) three-case shape. A refusal is constructed via `Refusal.of(Subject, String)` or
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

When a return value is unreachable, the headline of its error SHALL be the text of a selected refusal **instead of**
the headline of a missing conversion. The requirement "The error names the nearest reason" in
`realisation-validation` defines the selection. If more than one refusal is selected, the first one in the order of
the texts SHALL be the headline, and the one error SHALL show all of them as routes.

Refusals recorded on a goal that is reachable, or that no unreachable route from the return value contains, SHALL NOT
be reported. Two refusals against the same `Subject` SHALL both be shown; only byte-identical messages SHALL be
collapsed.

#### Scenario: A refusal replaces the generic message
- **WHEN** a return root is unreachable and the deepest miss carries the only refusal "cannot coerce 'abc' to int"
- **THEN** that message is the headline, and the error stands at the refusal's subject
- **AND** the headline of a missing conversion is not reported for that root

#### Scenario: A miss with no refusal keeps the generic message
- **WHEN** a return root is unreachable and no refusal is selected
- **THEN** the headline is the one of a missing conversion, with both types

#### Scenario: A refusal on an over-emitted intermediate is not reported
- **WHEN** a strategy refuses a goal that no unreachable route from the return value contains
- **THEN** that refusal produces no diagnostic

#### Scenario: Two distinct refusals against one subject both surface
- **WHEN** two strategies refuse the same `DirectiveInput` with different messages
- **THEN** one error shows both messages as routes, and names that input

#### Scenario: Identical refusal text is reported once
- **WHEN** two refusals carry the same subject and byte-identical message text
- **THEN** exactly one diagnostic is reported
