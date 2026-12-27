# Spec Delta

## MODIFIED Requirements

### Requirement: The entries of the sink of a reader

A reader SHALL be able to declare a binding, a mapping of all equal names of a source, optionally laid over a second object, an option of a binding, the named method of a binding, a property that is not set, a branch of the return value for a subtype, a named input of the method, and a rejection of a declaration. A rejection SHALL be reported in each case, also if nothing uses the declared target. The declared children of a target SHALL be derived from the bound paths.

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
