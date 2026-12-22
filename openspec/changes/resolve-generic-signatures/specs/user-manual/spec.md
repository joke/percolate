# Spec Delta

## ADDED Requirements

### Requirement: The manual documents generic base mappers

The mapper structure page SHALL show a mapper that inherits a method from a generic base type, with its generated class. The example SHALL be single-sourced from a compiled fixture and from real generation.

#### Scenario: The generic base mapper is documented
- **WHEN** the mapper structure page is read
- **THEN** it shows a generic base type, a mapper that supplies the type arguments, and the generated method with the resolved types
