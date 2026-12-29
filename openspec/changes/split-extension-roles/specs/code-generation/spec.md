# Spec Delta

## MODIFIED Requirements

### Requirement: Names of null-safe lambdas do not collide

The parameter of each lambda of a null-safe mapping or a null-safe access SHALL have a name that no parameter of the method, no local variable and no enclosing lambda uses. No part of percolate SHALL write a fixed name for such a parameter.

#### Scenario: Two nullable steps in a list element
- **WHEN** the path of a binding inside an element mapping has two nullable steps
- **THEN** each lambda parameter has its own name, and the generated code compiles

#### Scenario: A parameter with the name present
- **WHEN** a method has the parameter `@Nullable Optional<In> present`, and a binding reads `present.name`
- **THEN** the generated code compiles, and gives `null` for an absent parameter and for an empty one
