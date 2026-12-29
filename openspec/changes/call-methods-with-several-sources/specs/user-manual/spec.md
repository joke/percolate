# Spec Delta

## ADDED Requirements

### Requirement: The manual documents a named method with several parameters

The conversion-methods page SHALL show `using` without a `source` with a compiled example and its generated output. It SHALL say that names select the arguments, compare this form with `@Ambient`, and state the rule for a `null` argument. The pages for `@Map` and for several parameters SHALL link to it.

#### Scenario: Two parameters
- **WHEN** a reader looks for a value that needs two parameters of the mapper method
- **THEN** the page shows a method with both parameters, the binding with `using`, and the generated call

#### Scenario: Using or ambient
- **WHEN** a reader compares both ways
- **THEN** the page says that `@Ambient` passes a value through all called methods, and `using` without a `source` gives the parameters to one method

#### Scenario: Overloads for subtypes
- **WHEN** a reader has a method for `Pet` and one for `Duck` with the same name
- **THEN** the page says that the declared type selects between them, and links to `@MapSubtype` for a selection by the value

### Requirement: The manual documents the names of compiled classes

The manual SHALL list for sources, records, constructors, methods with a body and abstract methods when their parameter names are known. It SHALL recommend `-parameters` with the configuration for Gradle and Maven, and SHALL say that an incremental build reads unchanged classes of the same project from their class files.

#### Scenario: The error about unknown names
- **WHEN** an author searches the manual for the text of the error
- **THEN** the manual explains it and shows the configuration for Gradle and Maven

#### Scenario: Only the incremental build fails
- **WHEN** a mapper inherits an abstract method of the same project, and only an incremental build fails
- **THEN** the manual gives the cause and the solution
