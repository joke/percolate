# unmapped-properties Specification

## Purpose

Defines how percolate treats a property of a target that nothing sets and a property of a source that nothing reads: the level for each side, the places that set it, the properties that count, and how an author leaves out a property.

## Requirements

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

### Requirement: The most exact place sets the level

For each side on its own, the level SHALL come from the first of these places that states one: `@Unmapped` at the method, `@Unmapped` at the type with `@Mapper`, the compiler option. An `@Unmapped` that states no level SHALL be an error. Percolate SHALL NOT read `@Unmapped` from a supertype of the mapper. An inherited method SHALL keep its own `@Unmapped`.

#### Scenario: The method wins
- **WHEN** the mapper declares `@Unmapped(source = ERROR)`, and one method declares `@Unmapped(source = IGNORE)`
- **THEN** only the other methods report a source property that nothing reads

#### Scenario: The sides are independent
- **WHEN** the mapper declares `@Unmapped(source = ERROR)`, and one method declares `@Unmapped(target = WARN)`
- **THEN** this method has the level `ERROR` for the source and `WARN` for the target

#### Scenario: The mapper wins over the option
- **WHEN** the option for the source is `error`, and the mapper declares `@Unmapped(source = IGNORE)`
- **THEN** no source property of this mapper is reported

#### Scenario: An inherited method
- **WHEN** a mapper with `@Unmapped(source = ERROR)` inherits an abstract method without `@Unmapped`
- **THEN** the method has the level `ERROR` for the source

#### Scenario: No level
- **WHEN** `@Unmapped` stands at a method without a member
- **THEN** the compilation fails

### Requirement: A mandatory property is an error at each level

If a target cannot be created without a property, and nothing supplies it, the compilation SHALL fail at each level.

#### Scenario: A parameter of a constructor
- **WHEN** the level of the target is `IGNORE`, and nothing supplies the constructor parameter `id`
- **THEN** the compilation fails, and the error names `id`

#### Scenario: A mandatory and an optional property
- **WHEN** the level of the target is `WARN`, and nothing supplies the parameter `id` and the optional property `version`
- **THEN** the compilation fails, and the error names `id` but not `version`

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

### Requirement: A path reads a property

A property SHALL count as read if a source path of the method, also one from a `@MapAll`, ends at it, goes through it, or ends at an object that contains it. If a method of the author gets a complete object, each property of this object SHALL thus count as read. Two segments, also one in `@Ignore`, SHALL stand for the same property if an accessor reads the same member for both, or if their names are equal without regard to the case. The first segment SHALL be the name of the parameter as it is.

#### Scenario: A value of a mapping of equal names
- **WHEN** `@MapAll` supplies `name` from `person.name`
- **THEN** `person.name` is read

#### Scenario: An equal name with a different supply
- **WHEN** a method declares `@MapAll(source = "person")` and `@Map(target = "id", source = "customer.id")`, and `Person` has an `id` too
- **THEN** `person.id` is not read

#### Scenario: The name of a getter
- **WHEN** a method declares `@Map(target = "name", source = "person.getName")` and `@Ignore(source = "person.getPassword")`
- **THEN** `person.name` is read, and `person.password` is left out

#### Scenario: A name that only looks like a getter
- **WHEN** a class has the fields `issue` and `sue`, and a path reads `person.issue`
- **THEN** `person.sue` is not read

#### Scenario: A method that gets the complete object
- **WHEN** a method declares `@Map(target = "label", source = "person", using = "label")`
- **THEN** each property of `person` is read

#### Scenario: An accessor of a third party
- **WHEN** an accessor reads the segment `name` with the abstract method `fetchName()`, and a `@Map` or a `@MapAll` reads `person.name`
- **THEN** `person.fetchName` is not reported

#### Scenario: Two methods for one name
- **WHEN** a class has `getName()` and `name()`, and a path reads `person.getName`
- **THEN** `person.name` is read

#### Scenario: A method that is no getter
- **WHEN** an interface has `String isOpen()` and `String open()`, and the only path reads `person.isOpen`
- **THEN** `person.open` is not read

#### Scenario: A read without a member
- **WHEN** an accessor reads `x` and `y` with `node.get("x")` and `node.get("y")`, and states that it reads no member
- **THEN** a path to `node.x` does not read `node.y`

### Requirement: Only data counts as a property of a source

Percolate SHALL ask for a name of a source only if a source path can read it and it is data: the type or a superclass has an instance field with this name that is not `transient`, or an accessor reads the name with an abstract method whose result is not the type itself. The name of this method SHALL have no effect, and neither SHALL the case of the letters. Percolate SHALL ask for one method under one name. A source path MAY read each other name as before.

#### Scenario: A calculated value
- **WHEN** a class has the fields `first` and `last` and the methods `getFullName()`, `isAdult()`, `copy()` and `toBuilder()`
- **THEN** percolate asks only for `first` and `last`

#### Scenario: A record
- **WHEN** a record has the component `name` and the method `label()`
- **THEN** percolate asks only for `name`

#### Scenario: A field without an accessor
- **WHEN** a class has the private field `secret`, and no method reads it by its name
- **THEN** percolate does not ask for `secret`

#### Scenario: A field of a superclass in a compiled library
- **WHEN** a compiled superclass has the private field `id` and the method `getId()`
- **THEN** percolate asks for `id`

#### Scenario: A package-private field of a superclass in a different package
- **WHEN** a superclass in a different package has the package-private field `id` and the public method `getId()`
- **THEN** percolate asks for `id`

#### Scenario: An interface
- **WHEN** the source is an interface with `String getName()`, `default String getLabel()` and a `copy()` that returns the interface
- **THEN** percolate asks only for `name`

#### Scenario: An abstract method of a different convention
- **WHEN** an accessor of a third party reads `name` with the abstract method `fetchName()`, and a method declares `@Ignore(source = "person.name")`
- **THEN** the mapper compiles, and `person.fetchName` is not reported

#### Scenario: Two names for one method
- **WHEN** two accessors name the same abstract method as `name` and as `fetchName`, and no path reads it
- **THEN** the message names it one time

### Requirement: An author leaves out a property by name

`@Ignore` SHALL name one or more properties of the target, or one or more properties or parameters of the source. Percolate SHALL NOT report these. It SHALL be repeatable. A source path SHALL start with a parameter, and a target path with a property of the result, as in `@Map`. An `@Ignore` with both sides, with no side, or with an empty list SHALL be an error.

#### Scenario: More than one name
- **WHEN** the level of the source is `ERROR`, and a method declares `@Ignore(source = {"person.password", "person.age"})`
- **THEN** the mapper compiles, although nothing reads the two properties

#### Scenario: Both sides in more than one annotation
- **WHEN** a method declares `@Ignore(source = "person.password")` and `@Ignore(target = "version")`
- **THEN** both have an effect

#### Scenario: Both sides in one annotation
- **WHEN** a method declares `@Ignore(source = "person.password", target = "version")`
- **THEN** the compilation fails, and the error proposes two annotations

#### Scenario: A complete parameter
- **WHEN** the level of the source is `ERROR`, and a method declares `@Ignore(source = "note")` for a parameter that nothing reads
- **THEN** the mapper compiles

#### Scenario: A name without its parameter
- **WHEN** a method with the parameter `person` declares `@Ignore(source = "password")`
- **THEN** the compilation fails, and the error proposes `person.password`

### Requirement: A wrong name in Ignore is an error

An `@Ignore` for a source SHALL be an error if the name does not exist, if a source path reads it, or if the check of the source would not ask for it. An `@Ignore` for a target SHALL follow the rules of `target-construction`. The level SHALL have no effect on these errors.

#### Scenario: The library removes a property
- **WHEN** a method declares `@Ignore(source = "person.fax")`, and `fax` is removed from `Person`
- **THEN** the compilation fails, and the error names `person.fax`

#### Scenario: A property that is read
- **WHEN** a method declares `@Ignore(source = "person.name")`, and a `@Map` or a `@MapAll` reads `person.name`
- **THEN** the compilation fails, and the error says that it is read

#### Scenario: A property that nothing asks for
- **WHEN** a method declares an `@Ignore` for a calculated value, or for `order.customer.name` while only a path goes through `customer`
- **THEN** the compilation fails, and the error gives the reason

#### Scenario: A wrong name at the level IGNORE
- **WHEN** the level of the source is `IGNORE`, and `@Ignore` names a source property that does not exist
- **THEN** the compilation fails

#### Scenario: A correct name at the level IGNORE
- **WHEN** the level of the source is `IGNORE`, and `@Ignore` names a data property that nothing reads
- **THEN** the mapper compiles

### Requirement: One message names all properties of an object

Percolate SHALL give one message for each checked object of a source, with all its properties that nothing reads. The message SHALL propose a `@Map` and an `@Ignore` with the names. It SHALL stand at the `@MapAll` that reads the object, or else at the method. A warning SHALL be reported one time, and only if the mapper is generated.

#### Scenario: Two properties
- **WHEN** nothing reads `person.password` and `person.age`
- **THEN** one message names both, and proposes `@Ignore(source = {"person.password", "person.age"})`

#### Scenario: A mapper that is completed in a later round
- **WHEN** a mapper waits for a class that a different annotation processor generates, and the level is `WARN`
- **THEN** each warning is reported one time

### Requirement: A missing path suppresses the check of the source

A rejected or wrong declaration of the method, and also a property of the target that is an error because nothing supplies it, SHALL suppress the check of the source. A name in `@Ignore` that does not exist SHALL still be reported then.

#### Scenario: A wrong declaration
- **WHEN** a method has a `@Map` with a source that does not exist, and the level of the source is `ERROR`
- **THEN** only the wrong source is reported for this method

#### Scenario: A property of the target without a supply
- **WHEN** a mandatory property of the target has no supply, and the level of the source is `ERROR`
- **THEN** only the property of the target is reported for this method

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

#### Scenario: A replaced value with an accessor of a third party
- **WHEN** the level of the source is `ERROR`, the current object has the abstract method `fetchName()`, which an accessor reads as `name`, and a different declaration supplies `name`
- **THEN** nothing is reported for `current.fetchName`

### Requirement: A named method reads the parameters that it gets by name

If a method is named in `using` without a `source`, percolate SHALL treat each parameter of the mapper method with the name of one of its parameters as read, with all properties.

#### Scenario: Both parameters
- **WHEN** a binding declares `using = "label"` without a `source`, and `label` has the parameters `account` and `settings`
- **THEN** no property of `account` and `settings` is reported as unread

#### Scenario: One parameter
- **WHEN** the mapper method also has the parameter `theme`, and nothing reads it
- **THEN** percolate reports `theme` with the level of the source
