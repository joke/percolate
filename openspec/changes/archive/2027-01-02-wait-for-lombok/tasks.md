# Tasks

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. One path for all mappers

- [x] 1.1 Let `MapperStep.process` only record the names of the mappers, and run the pipeline for all pending ones in `endRound` (design D2). Remove `deferredNow`. Verify with `MapperStepSpec`: a mapper is generated at the end of its first round, a mapper with a transient error is tried again one time in each later round, and `flushDeferredDiagnostics` runs each pending mapper.
- [x] 1.2 Verify that the compile tests of all modules (`integrationTest`) pass without a change of the generated code. If the text of an error changes because `SourceTypes` is complete earlier, verify that the new text is correct, and name it in the commit.
- [x] 1.3 Add a compile test for "A generated type completes in a later round", with a small processor that generates the target, in both orders. Verify that it passes.

## 2. The wait for Lombok

- [x] 2.1 Write a compile test in `SameModuleLombokSpec` for each scenario of "Percolate waits until Lombok is done", with both orders. Change the existing test about the lost `surname` of a patch: it has one error in both orders. Verify that the setter and the delegate scenarios fail before 2.3, and commit the tests together with it.
- [x] 2.2 Provide in `ProcessorModule` if the processor of Lombok is on the path and the compiler is not Eclipse (design D3 and D4). Verify with `ProcessorModuleSpec`: one row for each combination.
- [x] 2.3 Add `LombokRounds` and ask it in `endRound` (design D1). `PercolateProcessor.postRound` gives it the new classes of the round. Verify with its unit spec: no Lombok, no class that uses it, an annotation at the class, at a member and at a nested class, each of the two quiet rounds, and a new class that starts the wait again. Verify that the tests of 2.1 pass.
- [x] 2.4 Add compile tests for the requirements about a visible mapper, a compilation without Lombok and the last round: `-Werror`, a small processor that reads the generated class, no class that uses Lombok, and a list of processors without Lombok. Lombok is always on the class path of these tests, so the scenario "Lombok is not on the processor path" is verified by the unit spec of 2.3. Verify that all pass.
- [x] 2.5 Move `LombokRounds` to the package `processor.lombok`, permit this package in the rule about raw annotations, and add the delta of `module-boundaries` (design D8). Verify with the tests of the rule, and with `openspec validate wait-for-lombok --strict`.

## 3. The manual

- [x] 3.1 Add the section about other processors to `getting-started.adoc`, and replace the advice about the order in `merging-changes.adoc`, `map-all-annotation.adoc` and `unmapped-properties.adoc` (design D7). Verify with `./gradlew antora --no-configuration-cache`, and verify that no page asks for an order of Lombok.
- [x] 3.2 Name the two limits of D9 in the section about Lombok in `getting-started.adoc`. Verify with `./gradlew antora --no-configuration-cache`.

## 4. Full verification

- [x] 4.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 4.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
