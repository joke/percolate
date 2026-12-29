# Spec Delta

## ADDED Requirements

### Requirement: A reader declares facts about a method that can be called

A reader SHALL be able to declare that a parameter of a method is a named scope input, with a visibility, and that a method is called only by its name. Percolate SHALL ask each reader for this for each method that it generates or can call, also of a used type, and one time for each method. There, a reader SHALL be able to declare nothing else. A reader that declares none of them SHALL work without a change.

#### Scenario: An annotation of a third party on a called method
- **WHEN** the reader of a third-party annotation declares the parameter `order` of a method of a used type as inherited, and the mapper method publishes `order`
- **THEN** the generated code gives the value to this method

#### Scenario: An annotation of a third party that hides a method
- **WHEN** the reader of a third-party annotation declares that a method is called only by its name
- **THEN** it has the same effect as `@OnlyByName`

#### Scenario: A used type that is a mapper
- **WHEN** a used type has methods with `@Map` declarations
- **THEN** a reader can declare the names of their parameters, and cannot declare a mapping for them

#### Scenario: A reader that throws
- **WHEN** a reader throws for a parameter of a used type
- **THEN** the compilation fails with an error that names the reader

## MODIFIED Requirements

### Requirement: The entries of the sink of a reader

A reader SHALL be able to declare a binding, a mapping of all equal names of a source, optionally laid over a second object, an option of a binding, the named method of a binding, a property that is not set, a branch of the return value for a subtype, the method that this one is a reverse of, and a rejection of a declaration. A named input is declared apart (see "A reader declares facts about a method that can be called"). A rejection SHALL be reported in each case, also if nothing uses the declared target. The declared children of a target SHALL be derived from the bound paths.

#### Scenario: A rejection
- **WHEN** a reader rejects a declaration
- **THEN** the compilation fails with the text of the reader at the position of the declaration

#### Scenario: Children of a target
- **WHEN** a reader binds `address.zip` and `address.city`
- **THEN** the target `address` has the children `zip` and `city`

#### Scenario: A branch beside a named method
- **WHEN** a reader declares a branch, and a different reader names the method of the return value
- **THEN** the branch is no option of the named method, and both have an effect

#### Scenario: Two inherited declarations with different branches
- **WHEN** two supertypes declare the same method with different branches
- **THEN** the compilation fails

#### Scenario: A mapping of equal names
- **WHEN** the reader of a third-party annotation declares a mapping of all equal names for a target
- **THEN** it has the same effect as a `@MapAll` with this target and this source

#### Scenario: A mapping of equal names over a second object
- **WHEN** the reader of a third-party annotation declares a mapping of all equal names with a second object
- **THEN** it has the same effect as a `@MapAll` with this `over`

#### Scenario: Two inherited declarations with a different second object
- **WHEN** two supertypes declare the same method with the same `@MapAll`, and only one of them has an `over`
- **THEN** the compilation fails

#### Scenario: A reverse of a third party
- **WHEN** the reader of a third-party annotation declares that a method is a reverse
- **THEN** it has the same effect as `@Reverse`

#### Scenario: Declarations of a third party
- **WHEN** the reader of a third-party annotation binds a target to a source at the first method
- **THEN** the reverse method gets the exchanged binding

### Requirement: One built-in reader for each annotation

`strategies-builtin` SHALL ship exactly nine readers, one per annotation: a `@Map`/`@MapList` reader, a
`@MapAll`/`@MapAllList` reader, a
`@MapEnum`/`@MapEnumList` reader, a `@MapSubtype`/`@MapSubtypeList` reader, an
`@Ignore`/`@IgnoreList` reader, an `@Unmapped` reader, an `@Ambient` reader, an `@OnlyByName` reader, and a `@Reverse` reader. Each SHALL live in the feature package of the
strategies it serves.

#### Scenario: One reader per annotation
- **WHEN** the built-in readers are enumerated
- **THEN** exactly nine are registered, reading `@Map`, `@MapAll`, `@MapEnum`, `@MapSubtype`, `@Ignore`, `@Unmapped`, `@Ambient`, `@OnlyByName`, and `@Reverse` respectively

#### Scenario: A reader ships beside its strategies
- **WHEN** the `@MapEnum` reader is located
- **THEN** it resides in the same package as `EnumConversion`

### Requirement: A reader is also called for a method with a body

Percolate SHALL call each reader also for the methods of the mapper with a body, so that a declaration without an effect is found. A reader SHALL NOT need a check of its own for such a method.

#### Scenario: A third-party annotation
- **WHEN** the reader of a third-party annotation declares a binding for a `default` method of the mapper
- **THEN** percolate reports that the declaration has no effect

#### Scenario: A scope input
- **WHEN** a reader only declares the name of a parameter of a `default` method
- **THEN** percolate reports no error
