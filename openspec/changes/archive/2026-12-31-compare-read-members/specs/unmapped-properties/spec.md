# Spec Delta

## MODIFIED Requirements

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
