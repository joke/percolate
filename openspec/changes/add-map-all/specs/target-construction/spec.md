# Spec Delta

## MODIFIED Requirements

### Requirement: Each property of a target has a supply

Each property of the form of a target class that is no extra SHALL have a binding, SHALL get one from a mapping of equal names (see `equal-name-mapping`), or SHALL be named in `@Unset`. A property without any of them SHALL be an error, for each form of construction.

#### Scenario: A forgotten property of a bean
- **WHEN** a bean has `setName` and `setVersion`, and the method declares only `name`
- **THEN** the compilation fails, and the error names `version`

#### Scenario: More than one forgotten property
- **WHEN** a method forgets three properties
- **THEN** one error names all three

#### Scenario: A property that a mapping of equal names does not supply
- **WHEN** a method declares `@MapAll(source = "person")`, and the target has a `version` that `Person` does not have
- **THEN** the compilation fails, and the error names `version`
