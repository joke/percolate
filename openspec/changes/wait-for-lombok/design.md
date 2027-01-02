# Design

## Context

See `proposal.md` for the reasons. `MapperStep` is the only class that knows about rounds. It runs the pipeline for a mapper in the round in which it finds it, and tries a mapper with only transient errors again at the end of each later round. The change `defer-unrealizable-mappers` (2026-06-23) added this. It excluded all knowledge of Lombok, because the deferral of a failed mapper seemed to be sufficient.

These facts come from experiments with Lombok 1.18.46 and 1.18.48 on JDK 25, with both orders of the processors:

| Fact | Effect |
|---|---|
| After each round with new classes, Lombok forces at least two more rounds, also if no class uses Lombok | percolate can wait without a round of its own |
| For classes of the first round: in the first of these two rounds, all members exist, except those of `@Delegate`. In the second one, those also exist | two rounds are necessary |
| For a class that another processor generates, Lombok can need longer, see D9 | two rounds are not always sufficient |
| A file that is written in the second round causes a new round, and after it Lombok forces two again | the generated mapper is not late |
| The annotations of Lombok stay visible after Lombok has processed them | they do not show that Lombok is done |
| Lombok has a flag that says that it runs. It is static, and it is not set in the first round if percolate is first | it cannot be used |
| A class that is generated in the last round causes a compiler warning, and no other processor sees it | always waiting for the last round is no solution |

In a spike, the real percolate began only in the third round. All cases of the specification that were tried gave the correct result in both orders.

**Warning: this is a shift in the architecture.** The processor gets knowledge about one foreign tool, which the change of 2026-06-23 excluded. The user decided this on 2027-01-02, with the condition that the knowledge is in one central place of the round processing. No stage, strategy, SPI type or part of the search gets it.

## Goals / Non-Goals

**Goals:**

- One class contains all knowledge about Lombok.
- There is one path for all mappers, with or without Lombok.

**Non-Goals:**

- No role of the SPI, and no artifact that connects the two processors, as MapStruct has.
- No general detection of changed classes, see D5.

## Decisions

### D1: The rule for the wait

The new class `LombokRounds` in the package `processor.lombok` (D8) answers one question at the end of a round: can percolate read the classes now?

```mermaid
flowchart TD
    E[End of a round] --> P{Lombok is on the<br/>processor path, and the<br/>compiler is not Eclipse?}
    P -- no --> R[Run the pending mappers]
    P -- yes --> U{A class of this or an earlier<br/>round has an annotation<br/>of Lombok?}
    U -- no --> R
    U -- yes --> Q{Two rounds without<br/>new classes?}
    Q -- yes --> R
    Q -- no --> W[Wait]
```

The wait counts from the last round with new classes, and not from the first round. So a mapper or a Lombok class that another processor generates later also gets its two rounds. A round with a Lombok class that follows directly after a round with new classes needs three rounds (found during verify). A later class does not shorten the wait for an earlier one.

```mermaid
sequenceDiagram
    participant J as javac
    participant P as percolate
    participant L as Lombok
    J->>P: round 1, new classes
    P->>P: record the mapper
    J->>L: adds most members, forces round 2
    J->>P: round 2, no new classes
    J->>L: adds the members of @Delegate, forces round 3
    J->>P: round 3, no new classes
    P->>P: run the pipeline, write MapperImpl
    J->>L: round 4, processes MapperImpl
```

*Alternative: wait for a fixed round number.* It is wrong for a class that is generated later. Rejected.

*Alternative: a hash of each class, and wait until it does not change.* A hash shows a change only after it occurred. In the first round, percolate must know that a change will come. With `@Delegate` and percolate first, the last change comes in the last round that can be used. Rejected.

### D2: The pipeline runs only at the end of a round

`MapperStep.process` records the names of the mappers. `endRound` runs the pipeline for all pending mappers, if `LombokRounds` permits it. Today there are two paths: the first try in `process`, and each later one in `endRound`. With one path, the set `deferredNow` is not necessary any more.

`PercolateProcessor.postRound` runs in the same call of the compiler as the step, so a mapper without Lombok is still generated in the same round. Only there, percolate knows the classes of the round. This has one more effect: `SourceTypes` already contains the classes of the first round when the pipeline runs for the first time.

*Alternative: keep the first try in `process`, and ask there.* The step does not know the classes of its round, and there are two places that can start a mapper. Rejected.

### D3: How percolate knows that Lombok runs

Two checks are necessary:

1. **The processor of Lombok can be loaded.** `ProcessorModule` provides this as one boolean value. It looks for the class `lombok.launch.AnnotationProcessorHider$AnnotationProcessor` with the class loader of percolate, and does not initialize it. The build tools load all processors of a path with one class loader.
2. **A class of the compilation uses Lombok.** `LombokRounds` looks at the new classes of each round and their members for an annotation from `lombok` or a package below it.

The first check alone is not sufficient. If Lombok is on the path but does not run, percolate would wait for rounds that never come, also for a mapper that has nothing to do with Lombok. Most compile tests of this repository are such a case. The second check alone is not sufficient either: code that was processed by `delombok` still contains `@lombok.NonNull`.

There is no list of annotations that add members. To wait for an annotation such as `@Slf4j` costs nothing, because Lombok forces the rounds in any case.

### D4: Eclipse

In Eclipse, Lombok is a part of the compiler, and its members exist when a processor runs. Percolate cannot expect more rounds there. So the value of check 1 is `false` if the name of the class of the `ProcessingEnvironment` starts with `org.eclipse.jdt.`. Percolate then works there as today.

The check excludes Eclipse and does not ask for javac, because a build tool can wrap the environment of javac.

Certainty: medium. This comes from knowledge of Lombok and Eclipse, and was not run.

### D5: No check for a class that changes later

Percolate could compare the classes that a mapper read with their state in a later round, and report an error. Lombok is the only common processor that needs it, and D1 solves that case. A test with the real Lombok in both orders fails if a new version of Lombok needs more rounds. Rejected, because nothing would use the check (YAGNI).

### D6: The last round

`flushDeferredDiagnostics` already runs each pending mapper one last time. It does not ask `LombokRounds`. A mapper for which the rounds did not come is thus generated or reported, and the compiler gives its warning about a late file.

### D7: The manual

`getting-started.adoc` gets one section about other processors. `merging-changes.adoc`, `map-all-annotation.adoc` and `unmapped-properties.adoc` lose their advice about the order of Lombok and refer to this section. It keeps the advice for a different processor that changes existing classes.

### D8: LombokRounds has its own package

*Decided by the coordinator during apply. The user was told and did not comment on it.*

`LombokRounds` reads the annotations of the classes. The rule `engine-reads-no-raw-annotation` permits this only outside the engine. So the class is the only one in the new package `processor.lombok`, and the rule names this package beside `processor.nullability` and `processor.declaration`. Only `MapperStep` uses it. The value of D3 stays in `ProcessorModule`.

*Alternative: keep the package `processor`, and exempt the class by its name.* Each other exemption is a package. Rejected.

*Alternative: put the class into `processor.declaration`, which is exempt already.* That package is for the declaration of `@Mapper`. Rejected.

### D9: Two limits for other processors that generate

*Decided by the user on 2027-01-02, after verify.* In the two cases below, a member of Lombok can be missing without a message. Both need a processor that generates mappers or Lombok classes. Percolate accepts them, and the specification and the manual name them. Each correction has a disadvantage for all builds or for the builds in question, and the cases are very rare.

**Percolate does not see the rounds before the first mapper.**

javac calls a processor for the first time in the first round with an annotation that the processor declares. `MapperStep` declares only `@Mapper`. If a different processor generates the only mappers, percolate never gets the classes of the earlier rounds. It does not know that a class uses Lombok, and it does not wait.

Reproduced with Lombok 1.18.46 and JDK 25: a class of the source has a `@Delegate` field, and a processor generates the mapper. With percolate first, two `@MapAll` supply the property, and percolate takes the other source without a message. The same gap stops the rule for the third round, if generating rounds come before the first `@Mapper` or Lombok class.

`BasicAnnotationProcessor.getSupportedAnnotationTypes` is final. So a correction changes what a step declares, against the requirements "MapperStep" and "PercolateProcessor". *Alternative: if the processor of Lombok is there, a step declares also `lombok.*`.* Rejected, see above. A temporary build with it reported the error in the reproduced case in both orders. With `*` instead, percolate also sees the generating rounds without Lombok classes.

**Generated Lombok classes.**

Lombok forces 2 to 5 rounds without new classes after a generated Lombok class. The number depends on all earlier rounds with new classes, and percolate cannot know it. The members of `@Delegate` exist only at the start of the last of these rounds. With two rounds of wait, percolate lost a setter of `@Setter` without a message if the class came after two other generating rounds. With the third round of D1, and a mapper in the source:

| Rounds of generation before the Lombok class | Result in the tried sequences |
|---|---|
| none, or one in the round directly before | correct |
| at most four, class without `@Delegate` | correct |
| two or more, class with `@Delegate`, percolate first | in some sequences a delegated member is missing |
| five or more | a member of Lombok can be missing, in some sequences in both orders |

*Alternative: percolate generates in the last round as soon as a generated class uses Lombok (D6).* This is always correct, but it gives a compiler warning about a late file in such a build, against the requirement "A generated mapper is visible to other processors". Rejected.

## Choices made during verify

- A mapper is named by its module and its type (`MapperName`). With the type alone, `Elements.getTypeElement` gives nothing if two modules of one compilation have a type of this name, and the mapper was lost without a message. It now gets the error of the compiler, as before D2.

## Choices made during apply

- The value of D3 is bound as `@Named("lombokProcesses")`. `ProcessorModule.lombokProcesses(processor, environment)` takes the two names as arguments, so that a unit test can give each combination of D3 and D4.
- `MapperStep` runs a mapper only if its type is complete, also in the first round. Before, only a later try checked this.
- `LombokRounds` has a written constructor, because Lombok does not copy `@Named`. Its one call is `isDone`. It records a use of Lombok only if the processor of Lombok is there.
- The fake `TypeElement` of the unit tests answers `accept`, so that the check for a complete type takes it as complete.

## Risks / Trade-offs

- [A new version of Lombok forces fewer or more rounds] → Fewer rounds: the mappers are generated in the last round (D6), with a compiler warning. More rounds: a member can be missing. The compile tests find both when the version of Lombok changes.
- [A different processor generates a class with `@Delegate` after other generating rounds] → See D9. A class that is generated in the round after one other generated class is correct with the third round of D1. The manual names the remaining cases.
- [A list of processors without Lombok, but with Lombok on the path] → Mappers of Lombok classes are generated in the last round (D6). The Lombok classes themselves are incomplete then, so such a build usually fails in any case.
- [Percolate reports its errors two rounds later] → The author does not see the rounds. The set of errors is smaller, because percolate does not report an error about an incomplete class.
- [Old versions of Lombok and other JDKs were not tried] → The rule uses only the forced rounds. The tests run with the version of the repository.
- [D2 changes the sequence for each mapper, also without Lombok] → The compile tests of all modules must pass without a change of their expected code.

## Migration Plan

An author changes nothing. A build that has Lombok first can keep this order. If a mapper was wrong without a message before, it can now have an additional assignment or an error, which is the purpose of the change.
