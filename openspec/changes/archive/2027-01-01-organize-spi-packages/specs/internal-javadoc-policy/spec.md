# Spec Delta

## ADDED Requirements

### Requirement: The Javadoc of the SPI describes only the contract

The Javadoc of `spi` SHALL describe what an author of an extension gives, gets and must do. It SHALL NOT name a change, a design decision, a stage or a class of the engine, and it SHALL NOT explain how the engine is built.

#### Scenario: A reference to a change
- **WHEN** the main sources of `spi` are searched for the name of an OpenSpec change or for a design decision such as `design D7`
- **THEN** nothing is found

#### Scenario: A rule that the author must follow
- **WHEN** a Javadoc says what percolate does with a value, such as that two requests with an equal `dedupKey` share one member
- **THEN** it stays, because the author depends on it
