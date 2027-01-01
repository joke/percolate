# Spec Delta

## MODIFIED Requirements

### Requirement: The types for methods are in the SPI and respect the package boundary

The new types `CallableMethods`, `MethodCandidate`, `Receiver`, `ThisReceiver` SHALL reside in `io.github.joke.percolate.spi.method`, which ships as the dedicated `percolate-spi` Gradle module (not as a sub-package of `percolate-processor`). They SHALL NOT import any class from `io.github.joke.percolate.processor.internal.graph` or `io.github.joke.percolate.processor.internal.stages.*`. This package boundary is enforced by the compile graph of the multi-module split: the `percolate-spi` module has no compile dependency on `percolate-processor`, so engine internals are unreachable from SPI sources.

The package SHALL be `@NullMarked` (see `null-marking`).

#### Scenario: New SPI types have no forbidden imports
- **WHEN** the import statements of `CallableMethods`, `MethodCandidate`, `Receiver`, and `ThisReceiver` are inspected
- **THEN** none reference any class in `io.github.joke.percolate.processor.internal.graph.*` or `io.github.joke.percolate.processor.internal.stages.*`
- **AND** the enforcement is structural: `percolate-spi`'s `build.gradle` declares no compile dependency on `percolate-processor`, so attempting such an import fails compilation

#### Scenario: SPI types live in the percolate-spi module
- **WHEN** the location of `CallableMethods.java`, `MethodCandidate.java`, `Receiver.java`, and `ThisReceiver.java` is inspected
- **THEN** all four reside under `spi/src/main/java/io/github/joke/percolate/spi/method/`
- **AND** none reside under `processor/src/main/java/`

## RENAMED Requirements

- FROM: `### Requirement: SPI types live in processor.spi and respect the package boundary`
- TO: `### Requirement: The types for methods are in the SPI and respect the package boundary`
