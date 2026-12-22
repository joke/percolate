# Spec Delta

## ADDED Requirements

### Requirement: The manual documents dependency injection

The manual SHALL contain a dependency injection page, co-located in the `processor` module and reachable from the navigation. The page SHALL show each component model with its generated class. The generated output SHALL be single-sourced from real generation.

#### Scenario: Each model has generated output
- **WHEN** the dependency injection page is read
- **THEN** it shows the generated class for `spring`, `jakarta`, `javax` and `cdi`
- **AND** each class is included from output that an end-to-end test wrote

#### Scenario: The page is reachable and module-owned
- **WHEN** the navigation and the source location of the page are inspected
- **THEN** the navigation contains an entry for dependency injection
- **AND** the page source is under `processor/src/docs/`

### Requirement: The dependency injection page states the limits of the models

The dependency injection page SHALL state that Dagger and Guice users write the binding from the mapper interface to the generated class. It SHALL state that a Dagger component must have the `@Singleton` scope to use the `jakarta` or `javax` model. It SHALL state that CDI mappers have the dependent scope.

#### Scenario: The limits are documented
- **WHEN** the dependency injection page is read
- **THEN** it states the binding step for Dagger and Guice, the scope requirement for Dagger, and the scope of CDI mappers

### Requirement: The compile-time switches reference documents component.model

The compile-time switches reference SHALL document `percolate.component.model` with its accepted tokens, its default, and its two error conditions. It SHALL link to the dependency injection page.

#### Scenario: The switch appears in the reference table and body
- **WHEN** the compile-time switches page is read
- **THEN** `percolate.component.model` appears in the switch table with the default `default`
- **AND** a section lists the accepted tokens and the errors for an unknown token and a missing annotation, and links to the dependency injection page
