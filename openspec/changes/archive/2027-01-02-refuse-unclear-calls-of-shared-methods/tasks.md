# Tasks

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. Different annotations

- [x] 1.1 Write a compile test for each scenario of "All declarations of a called method say the same to percolate". Run each case with a difference for both orders of the names, and check the text and the number of the errors. Verify that they fail before 1.2, and commit them together with it.
- [x] 1.2 Compare the keys and `isOnlyByName` of all declarations when percolate collects the callable methods, and report the error of design D1. Verify with the unit specs of the changed classes: an equal group, each difference, a group of abstract methods of the mapper, and a group with a body.

## 2. Different names

- [x] 2.1 Write a compile test for each scenario of "A call by name needs one name for each parameter", with both orders of the names. Verify that the cases with a difference do not give the error before 2.2, and commit them together with it.
- [x] 2.2 Add `unnamed` to `MethodCandidate`, and fill it in `CallParameters` for a class file without names and for different names (design D2). Read it in `ArgumentRefusals` in place of `ParameterNames`. `CallRules` does not change (design D2). Verify with their unit specs, and verify that the tests for a class file without parameter names pass without a change of their texts.
- [x] 2.3 Update the manual: the section about `using` without a `source` in `conversion-methods.adoc`, the page about ambient parameters, and the table for the SPI in `migration.adoc`. Name the solution for a type of a library. Verify with `./gradlew antora --no-configuration-cache`.

## 3. Full verification

- [x] 3.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 3.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
