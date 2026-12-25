# Spec Delta

## Purpose

Defines how percolate builds an object of a target class: which form of construction the class has, which properties it has, and when a mapping supplies all of them.

## ADDED Requirements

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

Each property of the form of a target class SHALL have a binding or SHALL be named in `@Unset`. A property without both SHALL be an error, for each form of construction.

#### Scenario: A forgotten property of a bean
- **WHEN** a bean has `setName` and `setVersion`, and the method declares only `name`
- **THEN** the compilation fails, and the error names `version`

#### Scenario: More than one forgotten property
- **WHEN** a method forgets three properties
- **THEN** one error names all three

### Requirement: An author can leave out a property

`@Unset` SHALL name one or more optional properties of the target. The generated code SHALL NOT set them, so the default of the class stays. A name that does not exist, that has a binding, or that is a parameter of the constructor SHALL be an error.

#### Scenario: A property with a default in the builder
- **WHEN** a method declares `@Unset("version")`, and the builder has a default for `version`
- **THEN** the result has the default of the builder

#### Scenario: A parameter of a constructor
- **WHEN** a method declares `@Unset("id")`, and `id` is a parameter of the constructor
- **THEN** the compilation fails

#### Scenario: A nested target
- **WHEN** a method binds `address.zip` and declares `@Unset("address.city")`
- **THEN** the generated code builds the address without the city
