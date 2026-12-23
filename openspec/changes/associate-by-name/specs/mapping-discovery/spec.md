# Spec Delta

## ADDED Requirements

### Requirement: A directive without a target describes the return value

The member `target` of `@Map` SHALL be optional. A `@Map` without `target` SHALL have the same meaning as `target = ""`: it binds the return value of the method. All rules for a binding SHALL apply to it, and an error at its target SHALL carry the annotation as its subject.

#### Scenario: The source of the return value
- **WHEN** a method declares `@Map(source = "ids")`
- **THEN** its return value is bound to the source path `["ids"]`

#### Scenario: Both forms are equal
- **WHEN** one mapper declares `@Map(source = "id")` and a different mapper declares `@Map(target = "", source = "id")` for the same method
- **THEN** the generated code is identical

#### Scenario: A source path with more than one segment
- **WHEN** a mapper declares `@Map(source = "u.name") String name(User u, Locale locale)`
- **THEN** the generated method returns the name of `u`

#### Scenario: The return value is bound two times
- **WHEN** a method declares `@Map(source = "a")` and `@Map(source = "b")`
- **THEN** the compilation fails with one duplicate error that carries the subject of the second annotation, and the error says that it is the return value
