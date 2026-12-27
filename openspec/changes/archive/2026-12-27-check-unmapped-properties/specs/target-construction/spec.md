# Spec Delta

## MODIFIED Requirements

### Requirement: Each property of a target has a supply

Each property of the form of a target class that is no extra SHALL have a binding, SHALL get one from a mapping of equal names (see `equal-name-mapping`), or SHALL be named in `@Ignore(target = …)`. A property without any of them SHALL be reported with the level of the target (see `unmapped-properties`), which is an error by default, for each form of construction. If this is no error, the default of the class SHALL stay.

#### Scenario: A forgotten property of a bean
- **WHEN** a bean has `setName` and `setVersion`, and the method declares only `name`
- **THEN** the compilation fails, and the error names `version`

#### Scenario: More than one forgotten property
- **WHEN** a method forgets three properties
- **THEN** one error names all three

#### Scenario: A property that a mapping of equal names does not supply
- **WHEN** a method declares `@MapAll(source = "person")`, and the target has a `version` that `Person` does not have
- **THEN** the compilation fails, and the error names `version`

### Requirement: An author can leave out a property

`@Ignore` SHALL name with its member `target` one or more optional properties of the target. The generated code SHALL NOT set them, so the default of the class stays. A name that does not exist, that has a binding, or that is a parameter of the constructor SHALL be an error.

#### Scenario: A property with a default in the builder
- **WHEN** a method declares `@Ignore(target = "version")`, and the builder has a default for `version`
- **THEN** the result has the default of the builder

#### Scenario: A parameter of a constructor
- **WHEN** a method declares `@Ignore(target = "id")`, and `id` is a parameter of the constructor
- **THEN** the compilation fails

#### Scenario: A nested target
- **WHEN** a method binds `address.zip` and declares `@Ignore(target = "address.city")`
- **THEN** the generated code builds the address without the city
