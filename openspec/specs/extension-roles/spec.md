# extension-roles Specification

## Purpose

Defines the roles that a class can have to extend percolate, how percolate finds an extension, what all extensions have in common, and what applies to one class with several roles.

## Requirements

### Requirement: Each role asks one question

The SPI SHALL have one interface for each role: a conversion, a form of construction, an accessor, a sequence, a presence type, a text form, a reader of annotations, and a strategy for rules of any kind. Each interface SHALL contain only what an answer to its question needs. No role SHALL be an abstract class.

#### Scenario: An author writes a conversion
- **WHEN** an author implements the role for conversions
- **THEN** the interface has one abstract method, and shows no method for constructions, paths or containers

#### Scenario: A class with a superclass
- **WHEN** an extension already extends a class of its author
- **THEN** it can have each role

### Requirement: An extension is registered one time

An extension SHALL be registered for the one service `Extension`, whatever roles it has. Percolate SHALL load all extensions with one `ServiceLoader` call for a compilation, and SHALL find the roles of each one from the interfaces that it implements. Percolate SHALL find its built-in extensions and those of a third party in the same way.

#### Scenario: A conversion of a third party
- **WHEN** a JAR on the annotation processor path registers a class for `Extension`, and the class implements `Conversion`
- **THEN** percolate asks it for each goal, as it asks a built-in conversion

#### Scenario: A class with two roles
- **WHEN** a registered class implements `Conversion` and `TextForm`
- **THEN** percolate uses both roles, without a second registration

#### Scenario: A role from a superclass
- **WHEN** a registered class inherits a role from its superclass
- **THEN** percolate uses this role

#### Scenario: More than one mapper
- **WHEN** a compilation has two mappers
- **THEN** percolate loads the extensions one time

### Requirement: An extension has a role

A registered class that has no role SHALL be a compile error that names the class. The error SHALL NOT depend on a mapper.

#### Scenario: Only the common interface
- **WHEN** a registered class implements `Extension`, but no role
- **THEN** the compilation fails with one error that names the class and the possible roles

### Requirement: Each extension declares its options

An extension of each role SHALL be able to declare the compiler options that it reads, with the values that each option takes. A declared option SHALL be a supported option of the processor, and a value that it does not take SHALL be an error of the compilation.

#### Scenario: A text form with an option
- **WHEN** a text form declares `money.symbol` with the values `code` and `sign`, and the compiler gets `-Amoney.symbol=x`
- **THEN** one error names the option, the value and the values that it takes

#### Scenario: One class with two roles
- **WHEN** a class with two roles declares an option
- **THEN** a wrong value gives one error

### Requirement: An exception of an extension names the extension

If an extension of any role throws, percolate SHALL report a compile error with its class, the mapper method and the message of the exception. For the type of a mapper, the error SHALL name the mapper. This includes each `Error`, apart from a `VirtualMachineError` that is not a `StackOverflowError`. The error SHALL NOT name a different extension that called it.

#### Scenario: A container of a third party
- **WHEN** the sequence `Box` of a third party throws, and the built-in mapping of sequences called it
- **THEN** the error names the class of `Box`

#### Scenario: A reader
- **WHEN** a reader throws for a mapper method
- **THEN** the error names the class of the reader and the method, and the compiler shows no stack trace

#### Scenario: A null pointer in a conversion
- **WHEN** a third-party conversion throws a `NullPointerException` for a goal
- **THEN** the error names the class of the conversion and the mapper method

#### Scenario: Before the first mapper
- **WHEN** an extension throws in its constructor, or while it states its options or the name of its container type
- **THEN** the error names its class, and percolate generates no mapper

#### Scenario: Other mappers
- **WHEN** a reader throws for one mapper
- **THEN** percolate generates the other mappers of the compilation

### Requirement: One class can have several roles

A class SHALL be able to implement each combination of roles, apart from a sequence that is also a presence type. Two roles SHALL NOT have a method or a nested type with the same name, unless it has the same meaning in both. Percolate SHALL create one instance of a class for a compilation, and SHALL use it for all its roles.

#### Scenario: All roles
- **WHEN** a class implements all roles apart from the presence type
- **THEN** it compiles, and each method answers one question

#### Scenario: A reader and its conversion
- **WHEN** one class reads an annotation and gives the conversion for it
- **THEN** a mapper with the annotation compiles

#### Scenario: Shared data
- **WHEN** a class with two roles reads a table in its constructor, and both roles use it
- **THEN** the table is read one time for the compilation

### Requirement: A container has one kind

A class that is a sequence and a presence type SHALL be a compile error that names the class. The error SHALL NOT depend on a mapper that uses the container.

#### Scenario: Both kinds
- **WHEN** a registered container implements `Sequence` and `Presence`
- **THEN** the compilation fails with one error that names the class and both kinds

### Requirement: A conversion gives only conversion steps

A conversion SHALL answer a goal with conversion steps, refusals or declines. A step SHALL state its label, its weight, its code and at most one input: a value of a type that percolate makes from the source, the source as it is, or none for a value that the author wrote. The input SHALL be non-null, also if the author of the step does not state it.

#### Scenario: A rule of a different kind
- **WHEN** the author of a conversion returns a rule that maps each element
- **THEN** the class does not compile

#### Scenario: A conversion that reads the source
- **WHEN** a conversion needs the constants of the source enum
- **THEN** it reads the source and the options from the goal

#### Scenario: A nullable source
- **WHEN** a `@Nullable Instant` feeds a conversion from `Instant` to a `@Nullable String`
- **THEN** the conversion gets only a present value
