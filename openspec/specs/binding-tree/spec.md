# binding-tree Specification

## Purpose

Defines how percolate resolves the names of a mapper before it searches for conversions, which declarations contradict each other, and how the errors are reported to the author.

## Requirements

### Requirement: Names are resolved before conversions

Percolate SHALL resolve each segment of each source path and target path against the properties of its type before it searches for a conversion. A name that does not exist SHALL be an error that names the type, its properties, and a similar name if there is one.

#### Scenario: A misspelled source
- **WHEN** a binding declares the source `person.nmae`, and `Person` has `name` and `age`
- **THEN** the error states that `person.nmae` does not exist, lists `name` and `age`, and proposes `person.name`

#### Scenario: A misspelled target
- **WHEN** a binding declares the target `agee` of `Human`
- **THEN** the error states that `Human` has no property `agee`, and lists the properties

#### Scenario: A missing parameter name
- **WHEN** a binding declares the source `name`, and the only parameter is `person` with a property `name`
- **THEN** the error proposes `person.name`

### Requirement: Contradictions are errors

Percolate SHALL report an error if a binding for a target and a binding for a part of it exist, if a path continues into a sequence, and if a target has more than one supply.

#### Scenario: A target and a part of it
- **WHEN** a method declares a source for `address` and a source for `address.zip`
- **THEN** the compilation fails, and the error names both

#### Scenario: A path into a sequence
- **WHEN** a method that returns `List<B>` declares the target `name`
- **THEN** the compilation fails, and the error proposes a method for one element

### Requirement: A path continues after an absent value

A source path SHALL continue after an `Optional` as after a `@Nullable` step. If the step is absent, the complete path SHALL be absent.

#### Scenario: A property of an optional value
- **WHEN** `getAddress()` returns `Optional<Address>`, and a binding declares the source `person.address.zip`
- **THEN** the value of the path is the zip of the address, or it is absent

### Requirement: All errors of a mapper appear together

Percolate SHALL report the errors of all methods and of all bindings in one compilation. It SHALL report each cause exactly one time, and SHALL NOT add a general error to it.

#### Scenario: Two broken methods
- **WHEN** two methods have two misspelled names each
- **THEN** the compilation reports four errors

### Requirement: An error uses the words of the author

An error SHALL name the method with its parameter types, and SHALL use only names and types that the author wrote. It SHALL be positioned at the declaration, or at the method if the compiler has no position for the declaration. It SHALL propose a solution.

#### Scenario: A missing conversion
- **WHEN** no conversion from `int` to `Color` exists for the binding of `person.age` to `color`
- **THEN** the error names the method, both types, the source `person.age` and the target `color`, and proposes the signature of a method

#### Scenario: A missing conversion for elements
- **WHEN** a method maps `List<A>` to `List<B>`, and no conversion from `A` to `B` exists
- **THEN** the error names `A` and `B` as the types of the elements, and does not name a stream or a call without an end
