# Spec Delta

## MODIFIED Requirements

### Requirement: Shared dump IO via GraphDumpWriter

The processor SHALL define a single collaborator `GraphDumpWriter` in package `io.github.joke.percolate.processor.internal.stages.dump` that owns the entire dump IO mechanism: the `ProcessorOptions.isDebugGraphs()` gate, the empty-graph skip, the errored-mapper skip, the per-scope partition, the `DotRenderer` pass, the `Filer.createResource(StandardLocation.SOURCE_OUTPUT, …)` write per scope, and the `IOException`→warning handling. `GraphDumpWriter` SHALL be `@Inject`-constructed and SHALL depend on `Filer`, `ProcessorOptions`, and the `DotRenderer` — **not** on any diagnostics collaborator, there being none: a write failure is recorded as a warning `Diagnostic` on the per-mapper `MapperContext` it is handed.

Each dump stage (`DumpFullGraphStage`, `DumpTransformsStage`, `DumpPlanStage`) SHALL delegate to `GraphDumpWriter`,
supplying a vertex-inclusion `Predicate<GraphVertex>` and its `<view>` infix: `full` includes every
vertex (`vertex -> true`) and additionally requests unreachable-dimming; `transforms` includes the
reachable vertices (`plan::reachable`); `plan` includes the in-plan vertices (chosen-producer membership).
`full` and `plan` SHALL additionally request refusal rendering; `transforms` SHALL NOT, so that view is
unchanged by this capability's refusal requirement.
All dump stages SHALL run **after** the expansion stage (there is no pre-expansion seed dump). A
`Filer`/`IOException` failure SHALL be recorded as a warning `Diagnostic`, SHALL NOT be an error, and SHALL
NOT abort the compile.

The file of a scope SHALL contain the edges with both ends in that scope. An element edge connects two scopes and SHALL be in no file.

#### Scenario: Option off writes no file for any view
- **WHEN** a dump stage runs with `ProcessorOptions.isDebugGraphs() == false`
- **THEN** no resource is created via `Filer`

#### Scenario: Empty graph writes no file even when option on
- **WHEN** a dump stage runs with the option on and the mapper's graph has no vertices
- **THEN** no resource is created via `Filer`

#### Scenario: One write per scope when option on
- **WHEN** a dump stage runs with the option on over a graph spanning several scopes
- **THEN** exactly one resource is created per scope

#### Scenario: Filer failure is a warning, not an error
- **WHEN** a dump stage runs with the option on and `Filer.createResource(...)` (or the subsequent write) throws `IOException`
- **THEN** a warning `Diagnostic` is recorded on the mapper's context
- **AND** no error is recorded
- **AND** the stage returns normally so the compile is not aborted

#### Scenario: Edge is partitioned to its from-node scope
- **WHEN** the files for a method scope and for its element scope are written
- **THEN** each port edge and each output edge is in the file of its scope, and the element edge is in neither file

#### Scenario: An errored mapper writes no file
- **WHEN** a dump stage runs for a mapper whose context already carries an error
- **THEN** no resource is created via `Filer`, so a refusal that failed the compile is explained by the diagnostic rather than by a dump

### Requirement: File naming

The processor SHALL write one DOT file per `(scope, view)` pair. Each file SHALL be named
`<MapperFQN>.<methodSimpleName>.<view>.dot`, where `<view>` is one of `full`, `transforms`, `plan`,
and `<methodSimpleName>` is the simple name of the scope's method. When two scopes of the same mapper
share a method simple name (overloads), the colliding files SHALL be disambiguated as
`<MapperFQN>.<methodSimpleName>-<n>.<view>.dot`, where `<n>` is a deterministic index assigned in a
stable order over the colliding scopes. There is no `seed` view: the graph starts empty and is grown
by expansion, so there is no pre-expansion snapshot to dump.

A single mapper with multiple scopes SHALL therefore produce one file per scope per view; the scopes
do not share a file.

A **child (element) scope** has no method of its own; its
file SHALL be named under its enclosing method with an `-elem` infix
(`<MapperFQN>.<enclosingMethod>-elem.<view>.dot`), rather than encoding the text of the scope into
the file name (which would compound for deep container nesting). Multiple element scopes under one
method SHALL be disambiguated by the same `-<n>` indexing as overloads.

#### Scenario: Child scope file uses the -elem infix under its enclosing method

- **WHEN** the `full` view is written for a mapper whose method `mapPeople` maps the elements of a
  container
- **THEN** the element scope's file is named `<MapperFQN>.mapPeople-elem.full.dot` (or `mapPeople-elem-<n>`
  when several element scopes share the method)

#### Scenario: File name encodes mapper, method, and view

- **WHEN** the `full` view is written for `com.example.PersonMapper`, scope `mapHuman(...)`
- **THEN** the file name passed to `Filer.createResource(...)` is `com.example.PersonMapper.mapHuman.full.dot`

#### Scenario: Each scope of a mapper gets its own file

- **WHEN** the `full` view is written for `com.example.PersonMapper` which has scopes `mapHuman(...)` and `mapAddress(...)`
- **THEN** two files are written: `com.example.PersonMapper.mapHuman.full.dot` and `com.example.PersonMapper.mapAddress.full.dot`

#### Scenario: Overloaded methods are disambiguated by index

- **WHEN** a mapper has two scopes whose method simple name is both `map`
- **THEN** the two `full` files are named with distinct `map-<n>` infixes (e.g. `...map-0.full.dot` and `...map-1.full.dot`), assigned in a stable order
