# Spec Delta

## ADDED Requirements

### Requirement: A value of a patch is never lost

If a `@MapAll` has an `over`, each data property of the object at its `source` that nothing reads and that no `@Ignore` names SHALL be an error at each level of the source. The message and its place SHALL be the same as for the level `ERROR`. The other objects of the method SHALL keep the level.

#### Scenario: A different name at the default level
- **WHEN** a method declares `@MapAll(source = "patch", over = "current")`, the patch has `surname`, and the target has only `lastName`
- **THEN** the compilation fails, and the error names `patch.surname`

#### Scenario: An explicit level
- **WHEN** the same method declares `@Unmapped(source = IGNORE)` or `@Unmapped(source = WARN)`
- **THEN** the compilation fails with the same error

#### Scenario: A property that is left out
- **WHEN** the same method declares `@Ignore(source = "patch.surname")`
- **THEN** the mapper compiles, and `lastName` has the current value

#### Scenario: A property that a different declaration reads
- **WHEN** the same method declares `@Map(target = "lastName", source = "patch.surname")`
- **THEN** the mapper compiles

#### Scenario: The current object at the default level
- **WHEN** the current object has `notes`, which the target does not have
- **THEN** nothing is reported for `current.notes`

### Requirement: A replaced value is not reported

A property of the object at `over` SHALL NOT be reported if a different declaration supplies the property of the target with the same name. The check SHALL NOT ask for such a property, so an `@Ignore` for it SHALL be an error. This SHALL NOT apply to the source of a `@MapAll` without an `over`.

#### Scenario: The patch replaces the value
- **WHEN** the level of the source is `ERROR`, and a `@MapAll(source = "patch", over = "current")` supplies `lastName` from the patch
- **THEN** nothing is reported for `current.lastName`

#### Scenario: An explicit declaration replaces the value
- **WHEN** the level of the source is `ERROR`, and `@Map(target = "lastName", source = "patch.surname")` supplies `lastName`
- **THEN** nothing is reported for `current.lastName`

#### Scenario: A property that the target does not have
- **WHEN** the level of the source is `ERROR`, and the target has no property `notes`
- **THEN** the message names `current.notes`

#### Scenario: The target is ignored
- **WHEN** the level of the source is `ERROR`, and a method declares `@Ignore(target = "version")`
- **THEN** the message names `current.version`, because no declaration supplies `version`

#### Scenario: An Ignore for a replaced value
- **WHEN** a method declares `@Ignore(source = "current.lastName")`, and the patch supplies `lastName`
- **THEN** the compilation fails, and the error says that a different declaration supplies `lastName`

## MODIFIED Requirements

### Requirement: Each side has a level

The check of the target and the check of the source SHALL each have a level. `ERROR` SHALL fail the compilation, `WARN` SHALL give a warning and generate the mapper, and `IGNORE` SHALL say nothing. The default SHALL be `ERROR` for the target and `IGNORE` for the source. The level SHALL NOT change the generated code. The object that a `@MapAll` lays over a second one SHALL be checked as with the level `ERROR`.

#### Scenario: The defaults
- **WHEN** a mapper has no level, the source has a `password` that nothing reads, and each property of the target has a supply
- **THEN** the mapper compiles without a message

#### Scenario: An error for the source
- **WHEN** the level of the source is `ERROR`, and nothing reads `person.password`
- **THEN** the compilation fails, and the error names `person.password`

#### Scenario: A warning for the source
- **WHEN** the level of the source is `WARN`, and nothing reads `person.password`
- **THEN** the mapper is generated, and one warning names `person.password`

#### Scenario: A lower level for the target
- **WHEN** the level of the target is `WARN` or `IGNORE`, and nothing sets the optional property `version`
- **THEN** the mapper is generated, and its code is the same as with `@Ignore(target = "version")`

### Requirement: The complete sources of a method are checked

If declarations build the target of a method from its parts, percolate SHALL check each parameter without `@Ambient` and the objects at the source path and at the `over` path of each `@MapAll`. It SHALL NOT check an object that a path only goes through. A method that converts its complete source SHALL have no check of the source.

#### Scenario: An object that a path goes through
- **WHEN** the only source paths are `order.customer.id` and `order.number`, and `Order` has the data `customer` and `number`
- **THEN** nothing is reported, although nothing reads the name of the customer

#### Scenario: The object of a second mapping of equal names
- **WHEN** a method also declares `@MapAll(source = "order.customer")`, and nothing reads `order.customer.name`
- **THEN** the message names `order.customer.name`

#### Scenario: The object below a patch
- **WHEN** the level of the source is `ERROR`, a method declares `@MapAll(target = "address", source = "patch", over = "current.address")`, and the target address has no property `floor`
- **THEN** the message names `current.address.floor`

#### Scenario: A parameter that nothing reads
- **WHEN** a method has the parameters `person` and `note`, and no source path starts with `note`
- **THEN** the message names the parameter `note`, and no property of it

#### Scenario: An ambient parameter
- **WHEN** no source path starts with an `@Ambient` parameter
- **THEN** nothing is reported for it

#### Scenario: An ambient source of a mapping of equal names
- **WHEN** a method declares `@MapAll(source = "context.customer")` for an `@Ambient` parameter `context`, and nothing reads `context.customer.user`
- **THEN** the message names `context.customer.user`, and `@Ignore(source = "context.customer.user")` leaves it out

#### Scenario: A method without a declaration for the parts
- **WHEN** a method has only `@MapSubtype` declarations for a sealed source
- **THEN** its source is not checked
