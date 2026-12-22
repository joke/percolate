# Tasks

## 1. Source selection

- [x] 1.1 Add compile tests in `strategies-builtin` for each case in the table of the design. Test both orders of the constructor parameters. Verify that each case fails in at least one order before the fix.
- [x] 1.2 Add a compile test for a binding without a possible conversion next to a source of the correct type. Verify that it compiles before the fix, and that the test expects an error for the target.
- [x] 1.3 Select the supply from the binding and the target path as in design D1. Verify that the tests from 1.1 and 1.2 pass, and that no code tests the kind of the scope.
- [x] 1.4 Remove the search for existing source values as in design D2. Update `SourceCandidatesSpec`, `PortSourceResolverSpec` and `ExpandStageDriverOrchestrationSpec`. Verify that the unit specs pass.

## 2. Documentation

- [x] 2.1 State in `map-annotation.adoc` that a target uses only its declared source. Verify that the Antora build succeeds.

## 3. Full verification

- [x] 3.1 Run `./gradlew check --no-configuration-cache` and verify that it passes without violations. NEVER continue if there are violations.
- [x] 3.2 Commit the completed work with `/commit-commands:commit`. Use a `fix!` type with a `BREAKING CHANGE` footer. Verify that the commit is signed off.

## Workflow follow-up

- Archive the change after the review requirements of the project are satisfied.
