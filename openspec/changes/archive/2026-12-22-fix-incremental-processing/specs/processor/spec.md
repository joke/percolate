# Spec Delta

## ADDED Requirements

### Requirement: Each generated file names its mapper as the originating element

The processor SHALL name exactly one originating element for each file that it writes. That element SHALL be the `@Mapper` type for which the file is written. This is the contract of the `isolating` category under which the processor is registered for Gradle.

#### Scenario: A generated class names its mapper type
- **WHEN** the processor writes the implementation of a mapper
- **THEN** the file is created with exactly one originating element, and that element is the mapper type

#### Scenario: A debug graph names its mapper type
- **WHEN** debug graphs are enabled and the processor writes a `.dot` file
- **THEN** the file is created with exactly one originating element, and that element is the mapper type

#### Scenario: Two mappers in one compilation do not share an originating element
- **WHEN** two mappers are compiled together
- **THEN** each generated class names only its own mapper type

#### Scenario: Gradle compiles incrementally
- **WHEN** a Gradle project with a mapper is compiled, one source file is changed, and the project is compiled again
- **THEN** Gradle does not report a full recompilation because of the originating elements of a generated type
