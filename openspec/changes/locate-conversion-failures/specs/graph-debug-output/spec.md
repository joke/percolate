# Spec Delta

## ADDED Requirements

### Requirement: A text dump shows the goals of a method

If the debug option is on, the processor SHALL write for each method an indented text outline of each goal, rule, refusal and decline, without the rule that leaves out routes. It SHALL mark the selected rules and the goals without a solution. It SHALL write a goal one time and refer to it by its number after that.

#### Scenario: A mapper without a plan
- **WHEN** a goal has no solution and the option is on
- **THEN** the dump shows this goal, each of its routes and each reason

#### Scenario: A goal with two users
- **WHEN** two rules need the same goal
- **THEN** the dump writes the goal one time, and the second place names its number

#### Scenario: The same compilation twice
- **WHEN** a mapper is compiled twice
- **THEN** the files are identical byte for byte

### Requirement: The error says where the dump is

An error of the search SHALL end with the name of the dump file, or, if the option is off, with the option that writes it.

#### Scenario: The option is off
- **WHEN** a method has no plan and the option is off
- **THEN** the error names `-Apercolate.debug.graphs=true`

## MODIFIED Requirements

### Requirement: GraphDumpWriter does the dump IO

The processor SHALL define one collaborator `GraphDumpWriter` in `io.github.joke.percolate.processor.internal.stages.dump` for the text and the IO of the dump: the `ProcessorOptions.isDebugGraphs()` option, the skip of a mapper with an earlier error, one rendering for each method, and one `Filer.createResource(StandardLocation.SOURCE_OUTPUT, …)` write for each file. A write failure SHALL be a warning `Diagnostic`, SHALL NOT be an error, and SHALL NOT stop the compile.

#### Scenario: Option off writes no file
- **WHEN** a mapper is compiled without the debug option
- **THEN** no resource is created via `Filer`

#### Scenario: Filer failure is a warning
- **WHEN** the write of a file throws `IOException`
- **THEN** a warning is recorded, no error is recorded, and the compile continues

#### Scenario: A mapper with an earlier error writes no file
- **WHEN** a mapper has an error before its dump is rendered
- **THEN** no resource is created via `Filer`

### Requirement: Names of the debug files

The processor SHALL write one file for each method, named `<MapperFQN>.<methodSimpleName>.txt`. When two methods of a mapper have the same simple name, the files SHALL be named `<MapperFQN>.<methodSimpleName>-<n>.txt`, where `<n>` is the position of the method among them.

#### Scenario: File name encodes mapper, method, and view
- **WHEN** the dump is written for the method `mapHuman` of `com.example.PersonMapper`
- **THEN** the file name is `com.example.PersonMapper.mapHuman.txt`

#### Scenario: Overloaded methods are numbered
- **WHEN** a mapper has two methods with the name `map`
- **THEN** the two files have the infixes `map-0` and `map-1`

## REMOVED Requirements

### Requirement: Two views show the goals of a mapper

**Reason**: One text dump shows each route and marks the selected rules.
**Migration**: Read the `.txt` file of the method.

### Requirement: The DOT text is deterministic

**Reason**: percolate writes no DOT files.
**Migration**: Read the `.txt` file of the method.
