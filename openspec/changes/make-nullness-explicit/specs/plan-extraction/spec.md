# Spec Delta

## ADDED Requirements

### Requirement: A total producer wins over a partial producer

Totality SHALL be the most significant component of the `Cost` vector. A producer whose subtree contains fewer partial Operations SHALL win, independent of weight. A partial Operation can throw for a valid input, for example the parsing of a text or a blocking read. The count SHALL include ports and child plans. An Operation that handles `null` or an empty `Optional` SHALL NOT be partial.

#### Scenario: A total producer beats a lighter partial one
- **WHEN** a Value has a total producer and a partial producer with a lower weight
- **THEN** extraction selects the total producer

#### Scenario: A partial producer is the only producer
- **WHEN** a date target is fed from a `String` source and only a parsing conversion exists
- **THEN** extraction selects the partial producer

## REMOVED Requirements

### Requirement: Total producers dominate partial producers
**Reason**: Its examples and scenarios depend on `requireNonNull`, `orElseThrow` and left-out elements, which no longer exist.
**Migration**: See "A total producer wins over a partial producer". The order of the cost components does not change.
