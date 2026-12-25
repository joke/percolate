# Spec Delta

## REMOVED Requirements

### Requirement: assembleExpansionPipeline factory
**Reason**: The factory and the graph that it describes do not exist.
**Migration**: See "Unit specs cover how collaborators work together" in `engine-test-quality`.

### Requirement: Engine tests drive ExpandStage through the factory
**Reason**: The factory and the graph that it describes do not exist.
**Migration**: See "Unit specs cover how collaborators work together" in `engine-test-quality`.

### Requirement: Tests assert over the bipartite surface directly
**Reason**: The factory and the graph that it describes do not exist.
**Migration**: See "Unit specs cover how collaborators work together" in `engine-test-quality`.

### Requirement: Unit tests mock the ResolveCtx seam
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "Unit specs mock the ResolveCtx seam".

## ADDED Requirements

### Requirement: Unit specs mock the ResolveCtx seam

Every `processor` and `spi` unit spec (`@Tag('unit')`) SHALL exercise its subject against a **mocked `ResolveCtx`** — a Spock `Mock()` stubbing only the seam questions its subject asks — with **mocked collaborators** for the subject's injected seams, and a **`Spy()` on the subject stubbing only a genuinely self-recursive call**. Any `javax.lang.model` value is passed through as a **never-stubbed opaque token**. There SHALL be **no javac in the unit path**: a unit spec SHALL NOT construct a `JavacTask`, compile a `@Mapper`, or stand up any shared type substrate. Specs SHALL be **example-based Spock** (`where:` tables for algebra/laws); **jqwik SHALL NOT be used**.

#### Scenario: A processor unit spec mocks the seam and its collaborators
- **WHEN** a `processor` unit spec drives its subject
- **THEN** it constructs `ResolveCtx ctx = Mock()` and mocks the subject's injected collaborators, and never constructs a `JavacTask` or compiles a `@Mapper`

#### Scenario: Self-recursion is isolated with a spy
- **WHEN** an engine method recurses into its own type structure
- **THEN** its spec spies the subject and stubs the recursive call

#### Scenario: Unit specs are example-based Spock
- **WHEN** the unit specs are inspected
- **THEN** no spec imports `net.jqwik`

## MODIFIED Requirements

### Requirement: Engine unit tests mock the seam; no shared type-system fixture module

Every `processor` and `spi` unit test SHALL exercise its subject against a mocked or faked `ResolveCtx`
(see "Unit specs mock the ResolveCtx seam"), needing no shared **javac** type-system fixture. No published
Gradle module SHALL exist whose sole purpose is to host engine-test infrastructure. `spi` SHALL export no
`testFixtures` type whose purpose is a javac substrate: `HarnessResolveCtx`, the shared-static `TypeUniverse`
fixture and the per-spec `PrivateTypeUniverse` fixture are all deleted, their last consumers having migrated
to the mocked/faked seam, with the sole genuinely-compiler-backed `TypeName.get(mirror)` leaf covered by the
compile-based feature-e2e layer instead. `spi`'s `testFixtures` export **no** javac-backed type.

Engine-bound helpers that a **compile-based** engine/e2e test still needs (`HarnessScope`, `TestFiler`, and the
Java `fixtures`) MAY remain co-located under `processor/src/test/` because they depend on engine internals
(`MapperContext`, `ProcessorModule`); they SHALL NOT be exported by any
other module. The e2e/doc compile tests continue to exercise the seam's real-javac implementation
(`CompileResolveCtx`) end-to-end.

#### Scenario: No separate test-support module
- **WHEN** `settings.gradle` is inspected
- **THEN** it does NOT include any module whose sole purpose is to host test infrastructure for the expansion engine

#### Scenario: HarnessResolveCtx, TypeUniverse, and PrivateTypeUniverse are all gone
- **WHEN** `spi`'s `testFixtures` are inspected
- **THEN** none of `io.github.joke.percolate.spi.test.HarnessResolveCtx`, `io.github.joke.percolate.spi.test.TypeUniverse`, or `io.github.joke.percolate.spi.test.PrivateTypeUniverse` exists
- **AND** `spi`'s `testFixtures` export no javac-backed (`JavacTask`/`Types`/`Elements`) type at all

#### Scenario: Compile-bound engine helpers stay next to the engine tests
- **WHEN** the source tree is inspected
- **THEN** any `HarnessScope`, `TestFiler`, or Java `fixtures` a compile-based engine/e2e test needs live under `processor/src/test/` and are exported by no other module
