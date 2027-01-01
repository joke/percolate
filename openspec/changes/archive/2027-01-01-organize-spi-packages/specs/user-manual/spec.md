# Spec Delta

## ADDED Requirements

### Requirement: The page for authors shows the packages of the SPI

The page for extension authors SHALL name each package of the SPI, what it is for, and the role that it belongs to.

#### Scenario: An author selects a role
- **WHEN** an author reads which role fits the question
- **THEN** the same table names the package of this role

#### Scenario: The shared packages
- **WHEN** an author looks for the package of `TypeUse`, `Codegen` or `MethodCandidate`
- **THEN** the page names it

### Requirement: The migration page shows the packages

The migration page SHALL list each package of the SPI with its types. It SHALL say that the built-in extensions are in a new package, that `SwitchStyle` is no part of the SPI, and that the name of the service does not change.

#### Scenario: An import that does not compile
- **WHEN** an author looks for `io.github.joke.percolate.spi.DirectiveReader`
- **THEN** the page names the package `io.github.joke.percolate.spi.directive`

#### Scenario: A file for the registration
- **WHEN** an author has the file `META-INF/services/io.github.joke.percolate.spi.Extension`
- **THEN** the page says that the name of the file stays
