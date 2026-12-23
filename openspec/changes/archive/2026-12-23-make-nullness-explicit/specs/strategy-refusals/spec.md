# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: Refusals SHALL render at the deepest unsatisfied miss`
- TO: `### Requirement: The nearest refusal explains an unreachable return root`

## MODIFIED Requirements

### Requirement: The nearest refusal explains an unreachable return root

When a return root is unreachable, the realisation renderer SHALL report the refusals of the selected `Value`
**instead of** the generic "no producer" message. The requirement "Closest-miss is the deepest unsatisfied port chain"
in `realisation-validation` defines the selection. When no refusal is selected, the generic message SHALL be reported
unchanged.

Refusals recorded on a `Value` that is reachable, or that no unreachable route from the return root contains, SHALL NOT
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
- **WHEN** a strategy refuses a minted intermediate `Value` that no unreachable route from the return root contains
- **THEN** that refusal produces no diagnostic

#### Scenario: Two distinct refusals against one subject both surface
- **WHEN** two strategies refuse the same `DirectiveInput` with different messages
- **THEN** both messages are reported, each positioned at that input

#### Scenario: Identical refusal text is reported once
- **WHEN** two refusals carry the same subject and byte-identical message text
- **THEN** exactly one diagnostic is reported
