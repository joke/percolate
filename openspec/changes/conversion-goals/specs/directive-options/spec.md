# Spec Delta

## MODIFIED Requirements

### Requirement: Directive options are declared by the author and consumed by a strategy

A directive SHALL carry **inputs** beyond its structural source path — every author-declared configuration
value a reader attached to the binding (see `directive-reading`). An input is **declared present** exactly when
a reader attached it; there is no sentinel comparison and no core-owned list of which inputs exist. A strategy
that reads an input to produce its `Rule` SHALL **stamp that input** onto the rule it emits (the
consumer declares consumption; no other component infers it). Strategies remain myopic: a strategy stamps only
inputs it actually read from the demand's `Directive`.

Consumption SHALL be recorded per **input instance**, not per key, so one entry of a repeated structured input
can be consumed while a sibling entry is not.

#### Scenario: A strategy stamps the input it consumed
- **WHEN** a temporal format strategy produces a value by reading the input keyed `format`
- **THEN** the emitted `Rule` carries that input among its consumed inputs

#### Scenario: A strategy that read no input stamps nothing
- **WHEN** `DirectAssign` produces a `String` target from a `String` source under a directive with no inputs
- **THEN** the emitted `Rule` carries an empty consumed set

#### Scenario: One entry of a repeated input is consumed, another is not
- **WHEN** two structured entries are declared under one key and the strategy can use only the first
- **THEN** the emitted spec stamps the first entry consumed and leaves the second unconsumed

#### Scenario: A new input needs no registration
- **WHEN** a reader attaches an input under a key no core class knows
- **THEN** it participates in declaration and consumption with no core change
