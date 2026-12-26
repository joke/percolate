# Strategy Refusals Spec

## Purpose

Defines the three answers of an `ExpansionStrategy`: a `Rule`, an empty stream meaning "not mine", or a `Refusal` carrying a text and an opaque `Subject`. A refusal is data, not a side effect — strategies never touch the `Messager`. A refusal belongs to the goal that was asked, and the realisation renderer reports it at the deepest unsatisfied goal in place of the generic message, so a strategy that recognised a goal but could not serve it explains why. `Subject` is an opaque position handle the SPI alone constructs, keeping javax positioning out of strategy code.

## Requirements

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

### Requirement: Subject SHALL be an opaque position handle constructed only by the SPI

The `percolate-spi` module SHALL define a `Subject` marker type and a `Subjects` factory exposing
`Subjects.of(Element, AnnotationMirror, AnnotationValue)` and `Subjects.none()`. The representation behind a
`Subject` SHALL be owned by the processor; no strategy SHALL be able to inspect or destructure one.

A strategy SHALL obtain a `Subject` only from a `DirectiveInput` it was handed, or from `Subjects.none()`; it
SHALL NOT construct a positioned subject itself. `Subjects.none()` SHALL resolve to the mapper type at emission
time.

#### Scenario: A strategy passes through a subject it received
- **WHEN** a strategy refuses because of a directive input it read
- **THEN** it passes that input's `subject()` into the refusal unchanged

#### Scenario: A refusal with no owning token falls back to the mapper type
- **WHEN** a refusal carries `Subjects.none()`
- **THEN** the emitted diagnostic is positioned at the mapper `TypeElement`

#### Scenario: Subject exposes no accessors to strategies
- **WHEN** the `Subject` type is inspected
- **THEN** it declares no accessor returning an `Element`, `AnnotationMirror`, or `AnnotationValue`

### Requirement: A refusal belongs to a goal and a strategy

A refusal SHALL be recorded for the goal that the strategy was asked for. Its text SHALL be created for the place that the error names, because one goal can have more than one place.

#### Scenario: One goal at two places
- **WHEN** two properties need the same refused conversion
- **THEN** the error names a property of the target and not the goal
