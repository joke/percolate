# Spec Delta

## ADDED Requirements

### Requirement: The manual documents used mappers

The manual SHALL contain a page for used mappers, co-located in the `processor` module and reachable from the navigation. It SHALL show a used mapper and a used handwritten class with the generated class. The code and the output SHALL be single-sourced from compiled fixtures and real generation.

#### Scenario: Both kinds of used type are shown
- **WHEN** the page is read
- **THEN** it shows a mapper that uses a different mapper and a handwritten class, and the generated class

### Requirement: The used mappers page states the rules

The used mappers page SHALL state which methods of a used type are available, the precedence rules, and that cyclic declarations are an error.

#### Scenario: The rules are documented
- **WHEN** the page is read
- **THEN** it states that the mapper itself wins, that the order of `uses` decides next, and that a closer type match wins between different signatures
- **AND** it states a solution for two mappers that need each other

### Requirement: The dependency injection page documents used types

The dependency injection page SHALL show the constructor of a mapper with used types for the `default` model and for one DI model. It SHALL state the conditions under which the `default` model can create a used type.

#### Scenario: The constructors are documented
- **WHEN** the dependency injection page is read
- **THEN** it shows both constructors of the `default` model and the one constructor of a DI model
