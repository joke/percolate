# Spec Delta

## MODIFIED Requirements

### Requirement: Deferrability SHALL be a property of the individual diagnostic

Each diagnostic SHALL be **transient** by default, meaning its cause may disappear in a later processing round.
A producer MAY mark a diagnostic **permanent**, meaning its cause holds in every round.

A mapper SHALL be deferred to a later round if and only if it is unrealised **and** every diagnostic recorded
for it is transient. A realised mapper SHALL never be deferred, and its diagnostics SHALL be emitted regardless
of their flag.

#### Scenario: A permanent diagnostic consumes the mapper
- **WHEN** a mapper is unrealised and one recorded diagnostic is marked permanent
- **THEN** the mapper is consumed and every recorded diagnostic is emitted

#### Scenario: An all-transient unrealised mapper is deferred
- **WHEN** a mapper is unrealised and every recorded diagnostic is transient
- **THEN** the mapper is deferred, nothing is emitted, and it is reprocessed in a later round

#### Scenario: A mapper realising on a later round reports nothing
- **WHEN** a mapper is deferred in one round because an upstream processor has not yet generated a member, and realises in a later round
- **THEN** no diagnostic recorded in the earlier round is emitted

#### Scenario: A realised mapper emits its diagnostics
- **WHEN** a mapper realises but a declared input was unconsumed
- **THEN** the mapper is consumed and the unconsumed-input diagnostic is emitted, whatever its transience

#### Scenario: A mapper still deferred at the end of processing reports
- **WHEN** processing ends with a mapper still deferred
- **THEN** the processor runs it one last time on the final round and emits the diagnostics of that run, each with the position of its declaration
