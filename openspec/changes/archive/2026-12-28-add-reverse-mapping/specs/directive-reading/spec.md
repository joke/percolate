# Spec Delta

## ADDED Requirements

### Requirement: A reader states what an option becomes in a reverse

A reader SHALL be able to state for each option that it is replaced by a different option in the reverse direction, that it is dropped, or that it cannot be reversed, with a reason. A reverse of a binding with an option without such a statement SHALL fail, unless the reverse method has an own declaration for the target.

#### Scenario: A replaced option
- **WHEN** a reader states a replacement for an option
- **THEN** the derived declaration has the replacement

#### Scenario: A reason
- **WHEN** a reader states that an option cannot be reversed
- **THEN** the compilation fails with this reason at the declaration of the reverse

#### Scenario: No statement
- **WHEN** an option of a third-party reader has no statement
- **THEN** the compilation fails, and the error asks for an own declaration

## MODIFIED Requirements

### Requirement: One built-in reader for each annotation

`strategies-builtin` SHALL ship exactly eight readers, one per annotation: a `@Map`/`@MapList` reader, a
`@MapAll`/`@MapAllList` reader, a
`@MapEnum`/`@MapEnumList` reader, a `@MapSubtype`/`@MapSubtypeList` reader, an
`@Ignore`/`@IgnoreList` reader, an `@Unmapped` reader, an `@Ambient` reader, and a `@Reverse` reader. Each SHALL live in the feature package of the
strategies it serves.

#### Scenario: One reader per annotation
- **WHEN** the built-in readers are enumerated
- **THEN** exactly eight are registered, reading `@Map`, `@MapAll`, `@MapEnum`, `@MapSubtype`, `@Ignore`, `@Unmapped`, `@Ambient`, and `@Reverse` respectively

#### Scenario: A reader ships beside its strategies
- **WHEN** the `@MapEnum` reader is located
- **THEN** it resides in the same package as `EnumConversion`

### Requirement: The entries of the sink of a reader

A reader SHALL be able to declare a binding, a mapping of all equal names of a source, optionally laid over a second object, an option of a binding, the named method of a binding, a property that is not set, a branch of the return value for a subtype, a named input of the method, the method that this one is a reverse of, and a rejection of a declaration. A rejection SHALL be reported in each case, also if nothing uses the declared target. The declared children of a target SHALL be derived from the bound paths.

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
