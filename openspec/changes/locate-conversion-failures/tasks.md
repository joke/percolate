# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec or compile test first, and verify that it fails.

## 1. Checks before the work

- [x] 1.1 Verify how javac shows a note on an element from a jar. Record in `design.md` if the emitter must leave it out.

## 2. The model and its renderer

- [x] 2.1 Add `related` to `Diagnostic` and print notes in `DiagnosticEmitter`. Verify with unit specs for each scenario of the delta of `diagnostics`.
- [x] 2.2 Add the model of a failure and its renderer with the codes, the first line and the labelled lines (design D1). Verify with unit specs on plain data.
- [x] 2.3 Build the chain and select the routes (design D2, D3). Verify with unit specs for each scenario of the chain and of the routes, and with two rules in both orders.
- [x] 2.4 Use the model in `RealisationDiagnosticsStage` and `ValidateAmbiguityStage`. Verify that the compile tests of `realisation-validation` pass with the new texts.

## 3. Declines and corrections

- [x] 3.1 Add `Decline`, the third consumer of `match`, and the separate correction of `Refusal`. Verify with unit specs.
- [x] 3.2 Declare declines in the method call, text and number strategies, and in the engine for an unusable shape (design D4). Verify with a compile test for each scenario of the delta of `strategy-refusals`.
- [x] 3.3 Give each built-in refusal a reason and, where one exists, a correction. Verify with the existing specs of the refusals.

## 4. Locations

- [x] 4.1 Give `Property` and `Read` a subject in the SPI and the built-ins (design D5). Verify with unit specs.
- [x] 4.2 Name each location in the text and add the notes (design D6). Verify with compile tests for a source in the compilation, a class from a jar, `-nowarn` and more than eight locations.

## 5. The manual and real mappers

- [x] 5.1 Write the page about errors with the codes, from compiled fixtures, and the migration notes. Verify against the delta of `user-manual` and with the Antora build.
- [x] 5.2 Compile a nested mapper with a missing conversion, one with a missing enum constant and one with a list of records. Verify that each error leads to the correction without the debug files, and copy the three errors into `design.md`.

## 6. Full verification

- [x] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 6.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
