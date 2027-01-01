# Spec Delta

## ADDED Requirements

### Requirement: The built-in extensions are outside of the SPI

Each class of `strategies-builtin` SHALL be in `io.github.joke.percolate.builtins` or in a subpackage of it. No module other than `spi` SHALL have a production class in `io.github.joke.percolate.spi` or in a subpackage of it.

#### Scenario: The package of a built-in extension
- **WHEN** the production classes of `strategies-builtin` are inspected
- **THEN** none of them is in `io.github.joke.percolate.spi` or in a subpackage of it

#### Scenario: The engine depends on a built-in extension
- **WHEN** a class of `processor` depends on a class in `io.github.joke.percolate.builtins`
- **THEN** the architecture suite fails and names the class

## MODIFIED Requirements

### Requirement: Inter-module dependencies obey the declared layering

The architecture suite SHALL enforce the module layering. `annotations` SHALL depend on nothing within percolate. `spi` SHALL depend only on `annotations`. `processor` SHALL depend on `spi` (and `annotations`) and SHALL NOT depend on any strategy module (`strategies-builtin`, `reactor`, `reactor-blocking`) in any scope. Strategy modules SHALL depend on `spi` in production and MAY depend on `processor` and `test-foundation` only in test scope. `test-foundation` SHALL depend on `processor` and SHALL NOT depend on any strategy module.

#### Scenario: The engine has no edge to any strategy
- **WHEN** the architecture suite analyses `processor`'s production and test classes
- **THEN** none of them depend on a class in any strategy module

#### Scenario: The harness stays strategy-agnostic
- **WHEN** the architecture suite analyses `test-foundation`
- **THEN** it depends on `processor` but on no strategy module

#### Scenario: A strategy's production code reaches the engine only through spi
- **WHEN** the architecture suite analyses a strategy module's production classes
- **THEN** they depend on `spi` and on the consumer's own types, and not on `processor` at all in production scope

#### Scenario: A subpackage of the SPI has no edge to the engine or to a strategy
- **WHEN** a type in a subpackage of `io.github.joke.percolate.spi` depends on `processor` or on a strategy module
- **THEN** the architecture suite fails and names the type
