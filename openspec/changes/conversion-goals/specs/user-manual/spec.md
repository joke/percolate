# Spec Delta

## ADDED Requirements

### Requirement: The manual shows a strategy for each question

The Extending section SHALL show a conversion, a container and an accessor for the goal interface, each with a compiled example. The migration page SHALL show the same three strategies before and after 2.0.0.

#### Scenario: An author migrates a conversion
- **WHEN** an author has a conversion for version 1.3
- **THEN** the migration page shows the same kind of conversion for 2.0.0

## MODIFIED Requirements

### Requirement: The manual includes an Extending section for strategy authors

The manual SHALL contain an Extending / SPI section aimed at strategy authors, co-located in the `spi`
module, that presents a **real, compiled custom strategy as its worked example** — the shipped `reactor`
container strategy — rather than a synthetic or prose-only description. The example SHALL be backed by a
behavioural e2e so the extension surface shown cannot drift from a working strategy.

The section SHALL additionally document the two extension roles a third party can implement and how they
differ: an `ExpansionStrategy`, which answers a single goal locally and may **refuse** it with a reason, and
a `DirectiveReader`, which reads an annotation the author wrote and declares bindings, inputs, scope inputs,
and rejections through a sink. It SHALL state when a reader rejects a declaration with `reject`, and when a strategy
refuses it. It SHALL state that a third-party annotation is supported through a reader with no
change to percolate itself.

#### Scenario: Extending section is reachable and uses a real strategy
- **WHEN** the manual's navigation is read
- **THEN** it contains an Extending (SPI) page whose worked example is the real `reactor` custom strategy,
  backed by a compiled behavioural e2e

#### Scenario: Both extension roles are documented
- **WHEN** the Extending section is read
- **THEN** it documents `ExpansionStrategy` and `DirectiveReader`, when to reach for each, how a strategy
  refuses a goal with a reason rather than emitting a diagnostic, and when a reader rejects rather than
  leaves the decision to a strategy

#### Scenario: Third-party annotation support is documented
- **WHEN** the Extending section is read
- **THEN** it shows that a third-party annotation is supported by shipping a `DirectiveReader`, with no change
  to percolate
