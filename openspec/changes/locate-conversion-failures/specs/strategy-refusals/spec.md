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
