# Spec Delta

## MODIFIED Requirements

### Requirement: A total producer wins over a partial producer

Totality SHALL be the most significant component of the `Cost` vector. A producer whose subtree contains fewer partial Operations SHALL win, independent of weight. A partial Operation can throw for a valid input, and percolate selected this risk, for example a blocking read. A conversion that the author declared, for example with a `format`, SHALL NOT be partial. The count SHALL include ports and child plans. An Operation that handles `null` or an empty `Optional` SHALL NOT be partial.

#### Scenario: A total producer beats a lighter partial one
- **WHEN** a Value has a total producer and a partial producer with a lower weight
- **THEN** extraction selects the total producer

#### Scenario: A partial producer is the only producer
- **WHEN** a `T` target is fed from a `Mono<T>` source and only a blocking read exists
- **THEN** extraction selects the partial producer
