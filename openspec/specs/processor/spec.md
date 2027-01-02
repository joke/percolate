# Processor Framework Spec

## Purpose

The processor framework defines the entry point and wiring contract for the annotation processor. `PercolateProcessor` extends `BasicAnnotationProcessor`, is registered via `@AutoService`, and obtains its `MapperStep` from a Dagger `ProcessorComponent` wired by `ProcessorModule`. `Pipeline` runs a fixed ordered list of `Stage`s per `@Mapper` type, constructing a fresh per-mapper context for each invocation. This spec pins those framework choices so the behavioural specs further down the pipeline can rely on them.

## Requirements

### Requirement: PercolateProcessor
`PercolateProcessor` SHALL extend `com.google.auto.common.BasicAnnotationProcessor` (not `javax.annotation.processing.AbstractProcessor`). It SHALL be registered via `@AutoService(Processor.class)` and declare the latest supported source version via `getSupportedSourceVersion()`. It SHALL NOT use `@SupportedAnnotationTypes`; supported annotations are derived from its `Step`s.

`PercolateProcessor` SHALL override `getSupportedOptions()` to declare a `Set<String>` containing at least `"percolate.debug.graphs"`.

#### Scenario: Class extends BasicAnnotationProcessor
- **WHEN** the source of `PercolateProcessor` is inspected
- **THEN** the declared superclass is `com.google.auto.common.BasicAnnotationProcessor`
- **AND** the class is annotated with `@AutoService(Processor.class)`
- **AND** the class is not annotated with `@SupportedAnnotationTypes`

#### Scenario: init() builds the Dagger component from ProcessingEnvironment
- **WHEN** `init(ProcessingEnvironment)` is invoked
- **THEN** a `ProcessorComponent` is created via `DaggerProcessorComponent` using the `ProcessingEnvironment`
- **AND** the component is retained for use by `steps()`

#### Scenario: steps() returns the configured MapperStep
- **WHEN** `steps()` is invoked after `init()`
- **THEN** the returned iterable contains exactly one `Step`: a `MapperStep` obtained from the Dagger component

#### Scenario: getSupportedOptions declares percolate.debug.graphs
- **WHEN** `getSupportedOptions()` is invoked
- **THEN** the returned `Set<String>` contains the value `"percolate.debug.graphs"`

### Requirement: ProcessorComponent
`ProcessorComponent` SHALL be a Dagger `@Component` with `modules = ProcessorModule.class`. It SHALL expose `MapperStep mapperStep()`. Its `@Component.Factory` SHALL accept a `ProcessorModule` instance (itself constructed with the `ProcessingEnvironment`), which is how the `ProcessingEnvironment` enters the graph.

#### Scenario: Component exposes MapperStep
- **WHEN** the source of `ProcessorComponent` is inspected
- **THEN** it declares `MapperStep mapperStep();` as a provision method
- **AND** it does not declare `Pipeline pipeline();` as a provision method (the pipeline is no longer obtained directly from the component)

### Requirement: ProcessorModule
`ProcessorModule` SHALL be a Dagger `@Module` exposing `@Provides` methods that extract collaborators from `ProcessingEnvironment`:
- `Elements` via `getElementUtils()`,
- `Types` via `getTypeUtils()`,
- `Messager` via `getMessager()`,
- `Filer` via `getFiler()`,
- `ProcessorOptions` parsed from `processingEnv.getOptions()`.

`ProcessorModule` SHALL additionally expose:
- a `@Named("discover")` `@Provides` method returning the discover-stage group, and a `@Provides` method returning the full ordered `List<Stage>` consumed by `Pipeline` (the discover group followed by the validation, expansion, dump, and generate stages) in declared order;
- a `@Singleton` `@Provides` method returning the `List<Extension>` with all extensions (loaded once via `ServiceLoader`, sorted by FQN);
- for each role that the engine asks for, a `@Provides` method returning the extensions of this list that have the role, in the same order.

`ResolveCtx` SHALL **not** be Dagger-provided: `ExpandStage` constructs a per-mapper `CompileResolveCtx(elements, types, callableMethods)` at expansion time (binding that mapper's callable-method index), so no `@Provides ResolveCtx` method exists and no `ThreadLocal` backs it.

The `ProcessorModule` class SHALL use `@RequiredArgsConstructor` to replace its manual constructor. The `processingEnvironment` field SHALL be `private final` with no explicit constructor.

#### Scenario: ProcessorModule provides the ordered Stage list
- **WHEN** the Dagger graph requests a `List<Stage>`
- **THEN** the `@Provides` method on `ProcessorModule` returns a list whose elements are, in order, instances of the discover stages (as a group), the duplicate-binding and source-root validation stages, `ExpandStage`, the consumption-rail stage, the realisation renderer, the ambiguity stage, the method-cycle stage, the three dump stages, and `GenerateStage`
- **AND** it contains no stage that interprets a mapping annotation or re-derives a strategy's decision

#### Scenario: ProcessorModule provides the directive readers
- **WHEN** the Dagger graph requests a `List<DirectiveReader>`
- **THEN** the `@Provides` method returns every reader discovered via `ServiceLoader`, in a deterministic order

#### Scenario: ProcessorModule provides all extensions
- **WHEN** the Dagger graph requests a `List<Extension>`
- **THEN** the list contains each extension one time, also one with several roles

#### Scenario: ProcessorModule provides the extensions of a role
- **WHEN** the Dagger graph requests the list of a role
- **THEN** it gets the same instances as in the `List<Extension>`, and there is no second `ServiceLoader` call

#### Scenario: ResolveCtx is constructed per mapper, not Dagger-provided
- **WHEN** the source of `ProcessorModule` is inspected
- **THEN** it declares no `@Provides ResolveCtx` method
- **AND** `ExpandStage.run(...)` constructs a `CompileResolveCtx(elements, types, ctx.getCallableMethods())` per mapper invocation

#### Scenario: ProcessorModule provides ProcessorOptions
- **WHEN** the Dagger graph requests a `ProcessorOptions`
- **THEN** the `@Provides` method on `ProcessorModule` is invoked with the bound `ProcessingEnvironment`
- **AND** it returns a `ProcessorOptions` whose fields reflect `processingEnv.getOptions()`

### Requirement: Stage interface

The processor SHALL define an interface `Stage` in package `io.github.joke.percolate.processor.internal.stages` such that every pipeline stage implements it. The interface signature is implementation-defined but SHALL allow stages to consume and produce state via a shared context carrier (a per-mapper `MapperContext` instance) so that downstream stages can read state produced by upstream stages.

The `Stage` interface and its context carrier SHALL be internal to the processor module. They are not part of any public API.

#### Scenario: Stage interface exists in the internal stages package
- **WHEN** the source of the `processor.internal.stages` package is inspected
- **THEN** an interface or abstract base type `Stage` exists in `io.github.joke.percolate.processor.internal.stages`

#### Scenario: All pipeline stages implement Stage
- **WHEN** the source of `DiscoverAbstractMethodsStage`, `DiscoverMappingsStage`, `DiscoverCallableMethodsStage`, `ValidateNoDuplicateTargetsStage`, `ValidateSourceParametersStage`, `ExpandStage`, `ExtractPlanStage`, `ValidateOptionConsumptionStage`, `RealisationDiagnosticsStage`, `DumpFullGraphStage`, `DumpPlanStage`, and `GenerateStage` is inspected
- **THEN** each declared type implements `Stage` (directly or transitively)

### Requirement: MapperStep
`MapperStep` SHALL implement `com.google.auto.common.BasicAnnotationProcessor.Step` and SHALL be a `@Singleton` `@Inject`-constructed by Dagger (so `PercolateProcessor.postRound` reaches the same instance). It SHALL declare exactly one annotation (`io.github.joke.percolate.Mapper`) via `annotations()` — the sole mapping annotation the `processor` module reads, because it decides **what to generate** rather than how a mapping behaves. Its `process(elementsByAnnotation)` SHALL only record the name of each `@Mapper`-annotated `TypeElement` as pending. At the end of each round, unless percolate waits for Lombok, it SHALL run `Pipeline.process(...)` for each pending mapper whose type is complete, and classify the outcome from the diagnostics that the context of the mapper collected:

- **Deferred** — if the mapper collected an error and every collected error diagnostic is transient, it SHALL stay pending, and the end of the next round SHALL try it again with an element that is resolved **by name**. Nothing SHALL be emitted; any collected `WARNING` diagnostic is not retained across the deferral and so is never emitted for that round.
- **Consumed** — otherwise (the mapper realised, or any collected error diagnostic is permanent) it SHALL no longer be pending, every diagnostic collected this round SHALL be emitted, and code generation SHALL have run only if it realised with no error.

`MapperStep` SHALL NOT reset any global diagnostic state; there is none. `process(...)` SHALL return an empty set, so `BasicAnnotationProcessor` never reports an error of its own for a pending mapper. `MapperStep` SHALL also expose `flushDeferredDiagnostics()` which, for each mapper that is still pending, resolves the mapper type by its qualified name, runs the pipeline one last time, and emits what it records, each diagnostic with the position of its declaration. The state that `MapperStep` holds across rounds SHALL be names only, with no `Element`, `TypeMirror` or diagnostic.

#### Scenario: MapperStep declares the @Mapper annotation
- **WHEN** `MapperStep.annotations()` is invoked
- **THEN** it returns a `Set` containing exactly the FQN `"io.github.joke.percolate.Mapper"`

#### Scenario: process() resets no global state
- **WHEN** `MapperStep.process(elementsByAnnotation)` is invoked
- **THEN** no global diagnostic registry is cleared, because diagnostics are collected per mapper

#### Scenario: A realised mapper is consumed and generated
- **WHEN** a `@Mapper` `TypeElement` realises with no collected error
- **THEN** `GenerateStage` emits its implementation
- **AND** the mapper is no longer pending

#### Scenario: An unrealised mapper with only transient diagnostics is deferred
- **WHEN** a `@Mapper` is unrealised and every collected diagnostic is transient
- **THEN** the mapper stays pending, and `process(...)` returned an empty set for it
- **AND** nothing is emitted this round

#### Scenario: A permanent diagnostic consumes the mapper
- **WHEN** a `@Mapper` collects a diagnostic marked permanent
- **THEN** the mapper is no longer pending (never deferred)
- **AND** every collected diagnostic is emitted and no implementation is generated

#### Scenario: A realised mapper with a permanent diagnostic emits it
- **WHEN** a `@Mapper` realises but collected a permanent diagnostic such as a declared-but-unconsumed input
- **THEN** the mapper is consumed, the diagnostic is emitted, and no implementation is generated

#### Scenario: A mapper that waits for Lombok
- **WHEN** a round ends while percolate waits for Lombok
- **THEN** the pipeline does not run for any mapper, and each one stays pending

### Requirement: Mapper realisation is deferred across rounds

A `@Mapper` that is unrealised and has collected only **transient** diagnostics SHALL be deferred across annotation-processing rounds rather than diagnosed in the round it is first seen, so that a type that a different processor generates becomes visible via by-name re-resolution in a later round. No binding artifact SHALL be required. This applies to a mapper that fails. A mapper that could succeed with an incomplete Lombok class is the subject of "Percolate waits until Lombok is done".

A further round occurs only while files are generated or another processor is active; deferral alone does not create one. Therefore the diagnostics of a deferred mapper SHALL NOT be emitted in a normal round. `PercolateProcessor` SHALL override `postRound(RoundEnvironment)` and, when `roundEnv.processingOver()` is `true`, invoke `MapperStep.flushDeferredDiagnostics()` for every mapper still pending — because `BasicAnnotationProcessor` does not invoke a `Step` at `processingOver`. The pipeline stages SHALL remain round-agnostic and idempotent.

A mapper without a solution, compiled without another processor, is deferred for the single round and then flushed at `processingOver`. Its own diagnostics are the only ones, because `BasicAnnotationProcessor` does not know of the deferral.

#### Scenario: Same-module Lombok type completes in a later round
- **WHEN** a `@Mapper` targets a same-compilation `@Value` (or `@Data`) type whose Lombok-generated constructor/accessors are not yet visible in the first round
- **THEN** the pipeline does not run for the mapper in that round, and the mapper stays pending
- **AND** after the rounds that Lombok forces, the re-resolved type exposes those members and the mapper realises and generates, with no diagnostic

#### Scenario: A generated type completes in a later round
- **WHEN** a `@Mapper` targets a type that a different annotation processor generates in the first round
- **THEN** the mapper is deferred
- **AND** in the next round the type exists, and the mapper realises and generates, with no diagnostic

#### Scenario: A refusal rendered on a deferrable round is not emitted early
- **WHEN** a `@Mapper` is unrealised in the first round and the deepest miss carries a transient refusal
- **THEN** that refusal is not emitted, and disappears entirely if the mapper realises in a later round

#### Scenario: Genuinely unrealisable mapper is diagnosed at processingOver
- **WHEN** a `@Mapper` is unrealised with only transient diagnostics and remains deferred when processing reaches `processingOver`
- **THEN** `PercolateProcessor.postRound` runs it one last time and emits the diagnostics of that run, each with the position of its declaration, and no second error names the same mapper

#### Scenario: A realised mapper leaves nothing deferred
- **WHEN** a deferred `@Mapper` realises in a later round
- **THEN** `MapperStep` consumes it (removes it from the pending set) and it is not flushed at `processingOver`

### Requirement: Filer-writing stages run only on the realised round

Because the pipeline re-runs on every deferral round but the `Filer` forbids reopening a written path, the stages that write through the `Filer` — `GenerateStage` and the three `Dump*Stage`s (via `GraphDumpWriter`) — SHALL run only when the mapper has realised and has collected no error. A deferred round SHALL write nothing. This makes a deferred-then-realised mapper write each artifact exactly once, on the round it realises.

A genuinely un-realisable mapper never reaches a realised round and therefore produces no generated type and no `.dot` debug graph; it is reported through its retained diagnostics only.

#### Scenario: A deferred-then-realised mapper writes each artifact once
- **WHEN** a `@Mapper` is deferred in one round and realises in a later round
- **THEN** neither `GenerateStage` nor any `Dump*Stage` writes through the `Filer` in the deferred round
- **AND** each generated type and each enabled `.dot` graph is written exactly once, in the realised round

#### Scenario: Debug graphs are only written for a realised mapper
- **WHEN** debug graphs are enabled and a `@Mapper` is unrealised
- **THEN** `GraphDumpWriter` writes no `.dot` file for that mapper that round

#### Scenario: A mapper with a collected error generates nothing
- **WHEN** a `@Mapper` collects an error diagnostic
- **THEN** `GenerateStage` writes no implementation for it

### Requirement: Stage classes follow the *Stage naming convention

Every processor pipeline stage that `implements Stage` SHALL have a class name ending in `Stage`,
reflecting that each stage progressively refines the one `MapperContext` and that there is no
separate intermediate graph artifact. Internal `*Phase` orchestration classes (which do not
`implement Stage`) are exempt.

#### Scenario: All Stage implementations end in Stage

- **WHEN** every class implementing `Stage` under `processor/src/main/java/.../stages/` is inspected
- **THEN** each class name ends with the suffix `Stage`

#### Scenario: Phase classes are exempt

- **WHEN** an internal orchestration class that does NOT implement `Stage` is inspected
- **THEN** it is permitted to use the `*Phase` suffix and is not subject to the `*Stage` rule

### Requirement: Each generated file names its mapper as the originating element

The processor SHALL name exactly one originating element for each file that it writes. That element SHALL be the `@Mapper` type for which the file is written. This is the contract of the `isolating` category under which the processor is registered for Gradle.

#### Scenario: A generated class names its mapper type
- **WHEN** the processor writes the implementation of a mapper
- **THEN** the file is created with exactly one originating element, and that element is the mapper type

#### Scenario: A debug graph names its mapper type
- **WHEN** debug graphs are enabled and the processor writes a `.dot` file
- **THEN** the file is created with exactly one originating element, and that element is the mapper type

#### Scenario: Two mappers in one compilation do not share an originating element
- **WHEN** two mappers are compiled together
- **THEN** each generated class names only its own mapper type

#### Scenario: Gradle compiles incrementally
- **WHEN** a Gradle project with a mapper is compiled, one source file is changed, and the project is compiled again
- **THEN** Gradle does not report a full recompilation because of the originating elements of a generated type

### Requirement: Pipeline of stages

`Pipeline` SHALL be constructor-injected by Dagger with a single ordered `List<Stage>` dependency provided by `ProcessorModule`. The list, in declared order, SHALL contain instances of: `DiscoverAbstractMethodsStage`, `DiscoverMappingsStage`, `DiscoverUsedTypesStage`, `DiscoverCallableMethodsStage`, `ValidateNoDuplicateTargetsStage`, `ValidateSourceParametersStage`, `ExpandStage`, `ExtractPlanStage`, `DumpFullGraphStage`, `ValidateOptionConsumptionStage`, `RealisationDiagnosticsStage`, `ValidateAmbiguityStage`, `ValidateMethodCyclesStage`, `DumpPlanStage`, `GenerateStage` (with the discover stages appearing first as a group).

Its `process(TypeElement)` method SHALL construct a fresh per-mapper context carrier, invoke each stage in list order against that context, and return **that per-mapper context carrier** (so `MapperStep` can read the recorded realisation outcome and the collected diagnostics). The `Pipeline` class SHALL use `@RequiredArgsConstructor(onConstructor_ = @Inject)`.

Pipeline ordering invariant: the single searching stage (`ExpandStage`) SHALL appear strictly before `ExtractPlanStage`, which SHALL appear before every stage that reads a plan. `DumpFullGraphStage` renders the view of each mapper, also of one without a plan. The stages that can only judge the finished plans — `ValidateOptionConsumptionStage`, `RealisationDiagnosticsStage`, `ValidateAmbiguityStage` and `ValidateMethodCyclesStage`, in this order — SHALL appear before `DumpPlanStage` and `GenerateStage`, so the per-mapper realisation outcome is recorded before the `Filer`-writing stages decide whether to write (see "Filer-writing stages run only on the realised round"). `GenerateStage` is a read-only consumer and SHALL appear last.

#### Scenario: Pipeline declares an ordered List<Stage> dependency
- **WHEN** the source of `Pipeline` is inspected
- **THEN** its constructor (generated by Lombok via `@RequiredArgsConstructor(onConstructor_ = @Inject)`) accepts a single `List<Stage>` parameter
- **AND** the constructor is `@Inject`-annotated by Lombok

#### Scenario: process() invokes the stages in declared order and returns the context
- **WHEN** `Pipeline.process(typeElement)` is invoked with the stage list
- **THEN** discover stages (`DiscoverAbstractMethodsStage`, `DiscoverMappingsStage`, `DiscoverCallableMethodsStage`) run first (as a group)
- **AND** `ValidateNoDuplicateTargetsStage`, `ValidateSourceParametersStage`, `ExpandStage`, `ExtractPlanStage`, `DumpFullGraphStage`, `ValidateOptionConsumptionStage`, `RealisationDiagnosticsStage`, `ValidateAmbiguityStage`, `ValidateMethodCyclesStage`, `DumpPlanStage`, `GenerateStage` run next in that order
- **AND** `RealisationDiagnosticsStage` runs before `ValidateAmbiguityStage`, the three dump stages and `GenerateStage`
- **AND** `process` returns the per-mapper context carrier (not `null`)

#### Scenario: Every dump stage follows the graph-building stage
- **WHEN** the declared stage order is inspected
- **THEN** `DumpFullGraphStage` appears after `ExpandStage` (whose graph it dumps)
- **AND** `DumpFullGraphStage` appears after `ExtractPlanStage`
- **AND** `DumpPlanStage` appears after `ExpandStage` (whose extracted plan it dumps)
- **AND** `GenerateStage` appears strictly after all dump stages

#### Scenario: Each process invocation has its own goals
- **WHEN** `Pipeline.process(typeElement)` is invoked twice with two different `TypeElement`s
- **THEN** the goals that `ExpandStage` makes on the second invocation are not those of the first
- **AND** no node or edge from the first invocation appears in the second graph

#### Scenario: A fresh per-mapper context is constructed per process invocation
- **WHEN** `Pipeline.process(typeElement)` is invoked twice
- **THEN** the context carrier observed by stages on the second invocation is not the same instance as the first
- **AND** no per-mapper state from the first invocation leaks into the second

### Requirement: The processor runs on each supported JDK

All artifacts SHALL have the same Java version, and SHALL load on the oldest JDK for which percolate generates code. This is JDK 11.

#### Scenario: JDK 11
- **WHEN** a mapper with an enum conversion is compiled with JDK 11
- **THEN** the mapper compiles, and the generated code uses a classic `switch`

### Requirement: Percolate waits until Lombok is done

If Lombok runs in a compilation, and a class of this compilation has an annotation of Lombok, percolate SHALL read the classes of the mappers only after Lombok has added all members. The order of percolate and Lombok on the processor path SHALL have no effect on the generated code and on the errors. The requirement "The wait for Lombok has two limits" names the exceptions.

#### Scenario: A setter of Lombok beside a handwritten one
- **WHEN** a target has a handwritten `setName` and a field `surname` with `@Setter`, and a method has one `@MapAll` for a source with both properties
- **THEN** the generated code sets `name` and `surname`, in both orders of the processors

#### Scenario: A getter from a delegate
- **WHEN** two `@MapAll` of a method can supply `surname`, and one of the two sources gets `getSurname()` from a `@Delegate` field
- **THEN** the compilation fails as with a handwritten getter, and the error names both sources, in both orders of the processors

#### Scenario: A value of a patch with a different name
- **WHEN** only the property `surname` of a patch gets its accessor from Lombok, and nothing reads it
- **THEN** the compilation fails, and the error names `patch.surname`, in both orders of the processors

#### Scenario: An annotation that Lombok puts on a getter
- **WHEN** a getter is from `@Getter(onMethod_ = @Nullable)`, and its value feeds a target that is not nullable
- **THEN** the compilation fails as with a handwritten `@Nullable` getter

#### Scenario: A wrong declaration
- **WHEN** a mapper of a Lombok class has a source that does not exist
- **THEN** the error is reported one time

### Requirement: The wait for Lombok has two limits

Percolate does not always wait long enough if a processor other than Lombok generates mappers or Lombok classes. It sees no round before the first `@Mapper`, and it cannot know how many rounds Lombok needs for a class that is generated after several rounds with new classes. In these two cases, a member of Lombok can be missing without a message. The user manual SHALL name both cases.

#### Scenario: Only generated mappers
- **WHEN** a different processor generates the only mappers of a compilation, a class of the source has a `@Delegate` field, and percolate is before Lombok on the processor path
- **THEN** percolate can read the class without the members of the delegate, and the manual names this case

#### Scenario: A Lombok class after several generated classes
- **WHEN** a different processor generates a class with annotations of Lombok after two or more rounds with new classes
- **THEN** a member that Lombok adds to this class can be missing, and the manual names this case

### Requirement: A generated mapper is visible to other processors

If percolate waits for Lombok, it SHALL generate its mappers before the last round, so that the compiler gives no warning about a late file and each other processor can process the generated classes.

#### Scenario: No warning
- **WHEN** a mapper of Lombok classes is compiled with the option `-Werror`
- **THEN** the compilation has no warning about a file that was created in the last round

#### Scenario: A processor that reads the generated class
- **WHEN** a different annotation processor processes the annotations of a generated mapper
- **THEN** it gets the generated class in a later round

### Requirement: A compilation without Lombok does not wait

Percolate SHALL generate a mapper in the round in which it is complete if Lombok does not run, or if no class of the compilation has an annotation of Lombok. In Eclipse, where Lombok is a part of the compiler and not a processor, percolate SHALL NOT wait for later rounds.

#### Scenario: Lombok is not on the processor path
- **WHEN** a class has the annotation `@lombok.NonNull`, and Lombok is not on the processor path
- **THEN** the mapper is generated in the first round

#### Scenario: No class uses Lombok
- **WHEN** Lombok is on the processor path, and no class of the compilation has an annotation of Lombok
- **THEN** the mapper is generated in the first round

### Requirement: No mapper is lost if the expected rounds do not come

If processing ends while percolate waits for Lombok, percolate SHALL process each waiting mapper in the last round. It SHALL generate the mapper or report its errors.

#### Scenario: Lombok is on the path but does not run
- **WHEN** Lombok is on the processor path, a class uses it, and the compiler has an explicit list of processors without Lombok
- **THEN** each mapper is generated, or its errors are reported
