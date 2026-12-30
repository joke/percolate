# Spec Delta

## ADDED Requirements

### Requirement: Only the type-boundary packages use the services of the compiler

Only the type-boundary packages SHALL depend on `javax.lang.model.util.Types` and `javax.lang.model.util.Elements`: the bare package `io.github.joke.percolate.processor`, and `processor.internal.stages.expand`, `processor.internal.stages.discover`, `processor.internal.stages.generate` and `processor.nullability`. The architecture suite SHALL enforce it for each other class, also for the SPI. A class MAY hold a `TypeMirror` or an `Element`.

#### Scenario: Engine and strategies depend on no Types/Elements
- **WHEN** the architecture suite examines the other packages of the engine and each module with strategies
- **THEN** none of them depends on `Types` or `Elements`, and each one asks `ResolveCtx`

#### Scenario: The boundary packages
- **WHEN** the architecture suite examines the wiring for Dagger, the implementation of the seam, the discovery, the generation of code and the reader of the nullness
- **THEN** their dependency on `Types` and `Elements` is permitted

#### Scenario: The SPI has no exception
- **WHEN** a type of `io.github.joke.percolate.spi`, such as `ResolveCtx`, depends on `Types` or `Elements`
- **THEN** the architecture suite fails

#### Scenario: A new leak outside the boundary fails the build
- **WHEN** a class outside of these packages gets a new dependency on `Types` or `Elements`
- **THEN** the architecture suite fails and names the class

## REMOVED Requirements

### Requirement: javax.lang.model.util (Types/Elements) is confined to the type-boundary packages

**Reason**: It permits the dependency for `ResolveCtx`, which no longer declares `types()` and `elements()`.

**Migration**: "Only the type-boundary packages use the services of the compiler" has the same rule without this exception.
