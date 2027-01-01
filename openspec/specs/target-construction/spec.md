# target-construction Specification

## Purpose

Defines how percolate builds an object of a target class: which form of construction the class has, which properties it has, and when a mapping supplies all of them.

## Requirements

### Requirement: The class decides how it is built

Percolate SHALL use the first of these forms that the target class has: a builder; the canonical constructor of a record; its only accessible constructor with parameters, with setters for the other properties; a constructor without parameters, with setters. The declarations of a mapper and a compiler option SHALL NOT have an effect on the form.

#### Scenario: One more declaration
- **WHEN** a class has a builder and a constructor for all properties
- **THEN** the generated code uses the builder, independent of the number of `@Map` declarations

#### Scenario: A record with a second constructor
- **WHEN** a record has an additional constructor with fewer parameters
- **THEN** the generated code uses the canonical constructor

#### Scenario: A constructor and setters
- **WHEN** a class has the constructor `Order(String id)` and the setter `setNote(String note)`
- **THEN** the generated code calls the constructor and then the setter

### Requirement: More than one constructor is an error

If a class has no builder and no constructor without parameters, and has more than one accessible constructor, percolate SHALL report an error that names the constructors and proposes a method of the author.

#### Scenario: Two constructors
- **WHEN** a class has only `T(String a)` and `T(String a, String b)`
- **THEN** the compilation fails, and the error names both constructors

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

### Requirement: A method of a builder can be no property

A method of a builder with one parameter SHALL be an extra of the form, and not a property of the class, if the class has no field and no accessor of its name and the other methods of the builder cover the data of the class: each instance field and each abstract accessor has a method of its name. Names are compared without their case. An accessor `is<X>` has the name `<X>` too, independent of its result. A binding MAY name an extra, and completeness SHALL NOT demand it.

#### Scenario: The method for one element of a Lombok @Singular field
- **WHEN** a builder has `tags(Collection)` and `tag(String)`, the class has the field `tags`, and a method declares only `tags`
- **THEN** the mapping compiles

#### Scenario: A forgotten property of a class without getters
- **WHEN** a builder has `tags` and `name` for the fields of a class without getters, and a method declares only `tags`
- **THEN** the compilation fails, and the error names `name`

#### Scenario: A method with a different name than its field
- **WHEN** a builder has `name` and `zip`, the class has the fields `name` and `zipCode`, and a method declares only `name`
- **THEN** the compilation fails, and the error names `zip`

#### Scenario: A method beside an accessor with is
- **WHEN** an abstract class has `String isOpen()` and no field `open`, its builder has `isOpen(String)` and `open(String)`, and a method declares only `isOpen`
- **THEN** the compilation fails, and the error names `open`

#### Scenario: A mapping of equal names beside an accessor with is
- **WHEN** the target is the same class, the source has `isOpen` and `open`, and a method declares `@MapAll`
- **THEN** the generated code sets `isOpen` and `open`

### Requirement: An inherited method of a builder is a property

A method that a builder inherits and that returns its self type SHALL count as a method of the builder. A static factory of the target SHALL win over one that the target inherits.

#### Scenario: A Lombok @SuperBuilder with a parent
- **WHEN** a class and its parent have `@SuperBuilder`, and a method declares only the property of the class
- **THEN** the compilation fails, and the error names the property of the parent

### Requirement: A type is complete before its members count

If a supertype of a type does not exist yet, percolate SHALL NOT generate a mapper that reads the members of the type, and SHALL try again in a later round.

#### Scenario: A superclass of a different annotation processor
- **WHEN** a target extends a class that an annotation processor generates, and a method does not declare an inherited property
- **THEN** the compilation fails, and the error names the inherited property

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

### Requirement: The error for a type without a form names each form

If no form of construction applies to a target, and the class itself does not prevent its creation, the error SHALL contain the reason of each form that gives one. A form of a third party SHALL be able to give a reason. A form that applies SHALL NOT be affected by the reason of a different form.

#### Scenario: Only the built-in forms
- **WHEN** an enum is the target of declared properties, so that no built-in form applies
- **THEN** the error says that it has no builder, that it is no record, and that it has no accessible constructor

#### Scenario: A form of a third party
- **WHEN** a third party adds a form for a static method `of`, and a class has no form
- **THEN** the error also contains the reason of this form

### Requirement: A guessed name does not show that a builder fits

The name `<X>` of an accessor `is<X>` with a result that is no `boolean` or `Boolean` SHALL keep a method of this name as a property. It SHALL NOT be a reason to take a different method for no property: a method SHALL be an extra only if a method of the builder has the name of a field, of an accessor or of the property of a getter.

#### Scenario: A derived accessor with is and no data
- **WHEN** a class has no instance field and no abstract accessor, but the method `public String isOpen()`, its builder has `open(String)` and `add(String)`, and a method declares `@MapAll` from a source with `open` and `add`
- **THEN** the generated code sets `open` and `add`
