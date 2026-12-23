# Spec Delta

## MODIFIED Requirements

### Requirement: Refusals SHALL render at the deepest unsatisfied miss

When a return root is unreachable, the realisation renderer SHALL descend the deepest unsatisfied port chain as
it does today and, at the miss, SHALL report the refusals recorded on that `Value` **instead of** the generic
"no producer" message. When the miss carries no refusal, the refusals of the nearest `Value` above it on the chain
with the same location SHALL be reported. When none of these carries a refusal, the generic message SHALL be
reported unchanged.

Refusals recorded on a `Value` that is reachable, or that is not on the deepest-miss chain of an unreachable
return root, SHALL NOT be reported. Two refusals against the same `Subject` SHALL both be reported; only
byte-identical messages SHALL be collapsed.

#### Scenario: A refusal replaces the generic message
- **WHEN** a return root is unreachable and the deepest miss carries a refusal "cannot coerce 'abc' to int"
- **THEN** that message is reported, positioned at the refusal's subject
- **AND** the generic "no plan for …" message is not reported for that root

#### Scenario: A miss with no refusal keeps the generic message
- **WHEN** a return root is unreachable, and neither the deepest miss nor a demand above it at the same location carries a refusal
- **THEN** the generic "no plan for … has no producer in the graph" message is reported unchanged

#### Scenario: A refusal on an over-emitted intermediate is not reported
- **WHEN** a strategy refuses a minted intermediate `Value` that is not on the deepest-miss chain
- **THEN** that refusal produces no diagnostic

#### Scenario: Two distinct refusals against one subject both surface
- **WHEN** two strategies refuse the same `DirectiveInput` with different messages
- **THEN** both messages are reported, each positioned at that input

#### Scenario: Identical refusal text is reported once
- **WHEN** two refusals carry the same subject and byte-identical message text
- **THEN** exactly one diagnostic is reported
