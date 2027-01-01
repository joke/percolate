# Spec Delta

## MODIFIED Requirements

### Requirement: A getter is named by its prefix and its result

In each built-in strategy, a method without parameters SHALL be a getter only if its name is `get<X>`, or `is<X>` with a `boolean` or `Boolean` result. `GetterPathResolver` SHALL list a getter under the name of its property. `MethodPathResolver` SHALL list each other method that it can read and that gives a value under the name of the method, but not `clone`, `hashCode` or `toString`. Neither SHALL list a static method.

#### Scenario: A getter with is
- **WHEN** a class has `boolean isActive()`
- **THEN** the list of its properties has `active`, and not `isActive`

#### Scenario: A name with is and a different result
- **WHEN** a class has `String isOpen()`, and a path names a property that the class does not have
- **THEN** the error lists `isOpen`, and no `open`

#### Scenario: An unread method with is
- **WHEN** the level of the source is `ERROR`, the source is an interface with `String isOpen()`, and no path reads it
- **THEN** the message names `person.isOpen`

#### Scenario: A read method with is
- **WHEN** the level of the source is `ERROR`, the source is an interface with `String isOpen()`, and a path reads `person.isOpen`
- **THEN** the mapper compiles, and the generated code calls `isOpen()`

#### Scenario: A builder of a class with such a method
- **WHEN** an abstract class has `String isOpen()` and no field `open`, and its builder has `isOpen(String)` and `open(String)`
- **THEN** `isOpen` and `open` are two properties of the target, and completeness demands both

#### Scenario: A static getter in the list of properties
- **WHEN** a class has `static String getDefault()`, and a path names a property that the class does not have
- **THEN** the error lists no `default`

#### Scenario: A field beside a static getter
- **WHEN** the level of the source is `ERROR`, and the source has the private field `count`, the method `static int getCount()` and no other way to read `count`
- **THEN** percolate does not ask for `count`
