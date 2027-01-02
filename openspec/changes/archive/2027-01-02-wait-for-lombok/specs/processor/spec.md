# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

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
