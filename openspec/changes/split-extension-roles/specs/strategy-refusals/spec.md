# Spec Delta

## MODIFIED Requirements

### Requirement: A strategy's answer SHALL be three-valued

`RuleStrategy.rules` SHALL return `Stream<Answer>`, where an `Answer` is
a **`Rule`**, a **`Refusal`** (carrying a `Subject`, a reason and possibly a correction) or a **`Decline`** (see "A strategy can say why it offers no route"). A
conversion SHALL give the same answers, with a conversion step in place of a `Rule`; the engine SHALL treat this step as a
`Rule` of the kind `CONVERT`. An empty stream SHALL continue to mean "this strategy does not apply" and SHALL NOT produce any diagnostic.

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
- **THEN** it returns a single conversion step, and the engine uses it as a `Rule`
