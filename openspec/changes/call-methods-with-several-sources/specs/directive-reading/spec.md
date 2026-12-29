# Spec Delta

## ADDED Requirements

### Requirement: A reader can declare a named method without a source

If a reader declares a named method for a binding without a source, the arguments of the method SHALL be the parameters of the mapper method with the same names. A reader SHALL need no additional declaration for this.

#### Scenario: A binding without a source
- **WHEN** a reader binds the target `label` without a source and declares the named method `label` for it
- **THEN** the method gets its arguments by name

#### Scenario: A default
- **WHEN** a reader declares a default, a source for its argument, and a named method
- **THEN** the method gets the one declared source, as before
