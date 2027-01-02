# Tasks

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. The result of a candidate

- [x] 1.1 Add `result` to `MethodCandidate`, fill it with the `TypeUse` of the kept declaration, and use it in `MethodCallBridge`, `PropertyTypes` and `GapText` (design D3). Verify with their unit specs, and verify that the compile tests pass without a change of the generated code.
- [x] 1.2 Update `extending.adoc` and the table for the SPI in `migration.adoc`. Verify with `./gradlew antora --no-configuration-cache`.

## 2. Different marks

- [ ] 2.1 Write a compile test for each scenario of `collection-modifiability`, with both orders of the names. Where possible, run the mapper and change the inner lists. Verify that the first scenario fails for one order before 2.2, and commit the tests together with it.
- [ ] 2.2 Combine the marks of the result of all declarations (design D1 and D2). Verify with the unit spec: one row for each row of the table in D1, one for a part at a second depth, and one for two result types with a different number of parts.
- [ ] 2.3 Add the rule to the limits in the section about modifiability in `collections.adoc`, beside the rule for a parameter. Verify with `./gradlew antora --no-configuration-cache`.

## 3. Full verification

- [ ] 3.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 3.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
