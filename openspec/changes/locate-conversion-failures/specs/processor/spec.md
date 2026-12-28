# Spec Delta

## MODIFIED Requirements

### Requirement: Stage interface

The processor SHALL define an interface `Stage` in package `io.github.joke.percolate.processor.internal.stages` such that every pipeline stage implements it. The interface signature is implementation-defined but SHALL allow stages to consume and produce state via a shared context carrier (a per-mapper `MapperContext` instance) so that downstream stages can read state produced by upstream stages.

The `Stage` interface and its context carrier SHALL be internal to the processor module. They are not part of any public API.

#### Scenario: Stage interface exists in the internal stages package
- **WHEN** the source of the `processor.internal.stages` package is inspected
- **THEN** an interface or abstract base type `Stage` exists in `io.github.joke.percolate.processor.internal.stages`

#### Scenario: All pipeline stages implement Stage
- **WHEN** the source of `DiscoverAbstractMethodsStage`, `DiscoverMappingsStage`, `DiscoverCallableMethodsStage`, `ValidateNoDuplicateTargetsStage`, `ValidateSourceParametersStage`, `ExpandStage`, `ExtractPlanStage`, `ValidateOptionConsumptionStage`, `RealisationDiagnosticsStage`, `DumpStage`, and `GenerateStage` is inspected
- **THEN** each declared type implements `Stage` (directly or transitively)

### Requirement: Filer-writing stages run only on the realised round

Because the pipeline re-runs on every deferral round but the `Filer` forbids reopening a written path, the stages that write through the `Filer` — `GenerateStage`, and the writer of the debug dump — SHALL write only when the outcome of the mapper is final. `GenerateStage` SHALL write only if the mapper has no error. A deferred round SHALL write nothing. This makes a deferred-then-realised mapper write each artifact exactly once, on the round it realises.

A mapper that never realises produces no generated type. It gets its debug dump, if the option is on, together with its errors.

#### Scenario: A deferred-then-realised mapper writes each artifact once
- **WHEN** a `@Mapper` is deferred in one round and realises in a later round
- **THEN** neither `GenerateStage` nor any the dump writer writes through the `Filer` in the deferred round
- **AND** each generated type and each enabled dump file is written exactly once, in the realised round

#### Scenario: Debug graphs are only written for a realised mapper
- **WHEN** the debug option is on and a `@Mapper` is deferred in a round
- **THEN** no dump file is written for that mapper in that round

#### Scenario: A mapper with a collected error generates nothing
- **WHEN** a `@Mapper` collects an error diagnostic
- **THEN** `GenerateStage` writes no implementation for it

### Requirement: Each generated file names its mapper as the originating element

The processor SHALL name exactly one originating element for each file that it writes. That element SHALL be the `@Mapper` type for which the file is written. This is the contract of the `isolating` category under which the processor is registered for Gradle.

#### Scenario: A generated class names its mapper type
- **WHEN** the processor writes the implementation of a mapper
- **THEN** the file is created with exactly one originating element, and that element is the mapper type

#### Scenario: A debug graph names its mapper type
- **WHEN** the debug option is on and the processor writes a dump file
- **THEN** the file is created with exactly one originating element, and that element is the mapper type

#### Scenario: Two mappers in one compilation do not share an originating element
- **WHEN** two mappers are compiled together
- **THEN** each generated class names only its own mapper type

#### Scenario: Gradle compiles incrementally
- **WHEN** a Gradle project with a mapper is compiled, one source file is changed, and the project is compiled again
- **THEN** Gradle does not report a full recompilation because of the originating elements of a generated type

### Requirement: Pipeline of stages

`Pipeline` SHALL be constructor-injected by Dagger with a single ordered `List<Stage>` dependency provided by `ProcessorModule`. The list, in declared order, SHALL contain instances of: `DiscoverAbstractMethodsStage`, `DiscoverMappingsStage`, `DiscoverUsedTypesStage`, `DiscoverCallableMethodsStage`, `ValidateNoDuplicateTargetsStage`, `ValidateSourceParametersStage`, `ExpandStage`, `ExtractPlanStage`, `DumpStage`, `ValidateOptionConsumptionStage`, `RealisationDiagnosticsStage`, `ValidateAmbiguityStage`, `ValidateMethodCyclesStage`, `GenerateStage` (with the discover stages appearing first as a group).

Its `process(TypeElement)` method SHALL construct a fresh per-mapper context carrier, invoke each stage in list order against that context, and return **that per-mapper context carrier** (so `MapperStep` can read the recorded realisation outcome and the collected diagnostics). The `Pipeline` class SHALL use `@RequiredArgsConstructor(onConstructor_ = @Inject)`.

Pipeline ordering invariant: the single searching stage (`ExpandStage`) SHALL appear strictly before `ExtractPlanStage`, which SHALL appear before every stage that reads a plan. `DumpStage` renders the dump of each mapper, also of one without a plan. The stages that can only judge the finished plans — `ValidateOptionConsumptionStage`, `RealisationDiagnosticsStage`, `ValidateAmbiguityStage` and `ValidateMethodCyclesStage`, in this order — SHALL appear before `GenerateStage`, so the per-mapper realisation outcome is recorded before it decides whether to write (see "Filer-writing stages run only on the realised round"). `GenerateStage` is a read-only consumer and SHALL appear last.

#### Scenario: Pipeline declares an ordered List<Stage> dependency
- **WHEN** the source of `Pipeline` is inspected
- **THEN** its constructor (generated by Lombok via `@RequiredArgsConstructor(onConstructor_ = @Inject)`) accepts a single `List<Stage>` parameter
- **AND** the constructor is `@Inject`-annotated by Lombok

#### Scenario: process() invokes the stages in declared order and returns the context
- **WHEN** `Pipeline.process(typeElement)` is invoked with the stage list
- **THEN** discover stages (`DiscoverAbstractMethodsStage`, `DiscoverMappingsStage`, `DiscoverCallableMethodsStage`) run first (as a group)
- **AND** `ValidateNoDuplicateTargetsStage`, `ValidateSourceParametersStage`, `ExpandStage`, `ExtractPlanStage`, `DumpStage`, `ValidateOptionConsumptionStage`, `RealisationDiagnosticsStage`, `ValidateAmbiguityStage`, `ValidateMethodCyclesStage`, `GenerateStage` run next in that order
- **AND** `RealisationDiagnosticsStage` runs before `ValidateAmbiguityStage` and `GenerateStage`
- **AND** `process` returns the per-mapper context carrier (not `null`)

#### Scenario: Every dump stage follows the graph-building stage
- **WHEN** the declared stage order is inspected
- **THEN** `DumpStage` appears after `ExpandStage` (whose graph it dumps)
- **AND** `DumpStage` appears after `ExtractPlanStage`
- **AND** `GenerateStage` appears strictly after it

#### Scenario: Each process invocation has its own goals
- **WHEN** `Pipeline.process(typeElement)` is invoked twice with two different `TypeElement`s
- **THEN** the goals that `ExpandStage` makes on the second invocation are not those of the first
- **AND** no node or edge from the first invocation appears in the second graph

#### Scenario: A fresh per-mapper context is constructed per process invocation
- **WHEN** `Pipeline.process(typeElement)` is invoked twice
- **THEN** the context carrier observed by stages on the second invocation is not the same instance as the first
- **AND** no per-mapper state from the first invocation leaks into the second
