# Spec Delta

## ADDED Requirements

### Requirement: The processor runs on each supported JDK

All artifacts SHALL have the same Java version, and SHALL load on the oldest JDK for which percolate generates code. This is JDK 11.

#### Scenario: JDK 11
- **WHEN** a mapper with an enum conversion is compiled with JDK 11
- **THEN** the mapper compiles, and the generated code uses a classic `switch`
