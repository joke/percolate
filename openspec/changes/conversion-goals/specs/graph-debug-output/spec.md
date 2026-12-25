# Spec Delta

## ADDED Requirements

### Requirement: Two views show the goals of a mapper

The full view SHALL show each goal, each rule and each refusal, and SHALL dim the goals and rules without a solution. The plan view SHALL show only the selected rules. Both SHALL be written after the search and only if the debug option is on.

#### Scenario: The plan view
- **WHEN** a goal has three rules with a solution
- **THEN** the plan view shows only the selected one

#### Scenario: A mapper without a plan
- **WHEN** a goal has no solution
- **THEN** the full view is written, and shows this goal and its refusals

### Requirement: The DOT text is deterministic

The processor SHALL define a `DotRenderer` in `io.github.joke.percolate.processor.internal.stages.dump` that produces a DOT text of the goals and rules of **one method plan**, from the root of the plan. It SHALL draw each goal once. It SHALL escape `"` and `\` in each label. The same plan SHALL give the same text, byte for byte.

#### Scenario: Output is byte-stable across runs
- **WHEN** the same mapper is compiled twice
- **THEN** the files are identical byte for byte

#### Scenario: A goal with two users
- **WHEN** two rules have a premise with the same goal
- **THEN** the goal is one vertex with two edges

#### Scenario: Special characters in labels
- **WHEN** a label contains `"` or `\`
- **THEN** the character is escaped, so that Graphviz can read the output

### Requirement: GraphDumpWriter does the dump IO

The processor SHALL define one collaborator `GraphDumpWriter` in `io.github.joke.percolate.processor.internal.stages.dump` for the text and the IO of both views: the `ProcessorOptions.isDebugGraphs()` option, the skip of a mapper with an error, one `DotRenderer` pass for each method, and one `Filer.createResource(StandardLocation.SOURCE_OUTPUT, …)` write for each file. A write failure SHALL be a warning `Diagnostic`, SHALL NOT be an error, and SHALL NOT stop the compile.

#### Scenario: Option off writes no file
- **WHEN** a mapper is compiled without the debug option
- **THEN** no resource is created via `Filer`

#### Scenario: Filer failure is a warning
- **WHEN** the write of a file throws `IOException`
- **THEN** a warning is recorded, no error is recorded, and the compile continues

#### Scenario: A mapper with an earlier error writes no file
- **WHEN** a mapper has an error before its view is rendered
- **THEN** no resource is created via `Filer`

### Requirement: Names of the debug files

The processor SHALL write one DOT file per `(method, view)` pair. Each file SHALL be named `<MapperFQN>.<methodSimpleName>.<view>.dot`, where `<view>` is `full` or `plan`. When two methods of a mapper have the same simple name, the files SHALL be named `<MapperFQN>.<methodSimpleName>-<n>.<view>.dot`, where `<n>` is the position of the method among them.

#### Scenario: File name encodes mapper, method, and view
- **WHEN** the `full` view is written for the method `mapHuman` of `com.example.PersonMapper`
- **THEN** the file name is `com.example.PersonMapper.mapHuman.full.dot`

#### Scenario: Overloaded methods are numbered
- **WHEN** a mapper has two methods with the name `map`
- **THEN** the two `full` files have the infixes `map-0` and `map-1`

## REMOVED Requirements

### Requirement: Bipartite DOT rendering
**Reason**: It describes values and operations of the old graph.
**Migration**: See "Two views show the goals of a mapper". The `transforms` view has no replacement.

### Requirement: Three dumps over the bipartite graph
**Reason**: It describes values and operations of the old graph.
**Migration**: See "Two views show the goals of a mapper". The `transforms` view has no replacement.

### Requirement: The full and plan dumps render inadmissible productions
**Reason**: It describes values and operations of the old graph.
**Migration**: See "Two views show the goals of a mapper". The `transforms` view has no replacement.

### Requirement: Deterministic DOT renderer
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "The DOT text is deterministic".

### Requirement: Shared dump IO via GraphDumpWriter
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "GraphDumpWriter does the dump IO".

### Requirement: File naming
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "Names of the debug files".
