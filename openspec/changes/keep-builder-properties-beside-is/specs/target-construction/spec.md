# Spec Delta

## MODIFIED Requirements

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
