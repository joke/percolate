## ADDED Requirements

### Requirement: A reader is also called for a method with a body

Percolate SHALL call each reader also for the methods of the mapper with a body, so that a declaration without an effect is found. A reader SHALL NOT need a check of its own for such a method.

#### Scenario: A third-party annotation
- **WHEN** the reader of a third-party annotation declares a binding for a `default` method of the mapper
- **THEN** percolate reports that the declaration has no effect

#### Scenario: A scope input
- **WHEN** a reader only publishes a scope input for a `default` method
- **THEN** percolate reports no error
