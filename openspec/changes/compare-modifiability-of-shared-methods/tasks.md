# Tasks

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. The comparison

- [x] 1.1 Write a compile test for each new scenario of `mapper-discovery` and `collection-modifiability`, in `InheritedMethodMatrixSpec` or in a new spec beside it. Run each error case with both orders of the names of the interfaces, and check the text of the error. Use a component model with injection for the used type, because the default one cannot create an interface. Verify that the error cases fail before 1.2, and commit them together with it.
- [x] 1.2 Add `haveEqualMarks` to `SharedSignatures` (design D2). Verify with `SharedSignaturesSpec`: one row for each row of the table in D2, one for a mark at a parameter, and one that shows that the same mark at the result and at a parameter is different.
- [x] 1.3 Call it in `DiscoverAbstractMethodsStage.declarationOf` between the two steps that exist, with the text of D4. Verify with `DiscoverAbstractMethodsStageSpec`, and verify that the tests of 1.1 pass.
- [x] 1.4 Verify that the tests in `InheritedMethodMatrixSpec`, `UnmodifiableMatrixSpec`, `ModifiabilityMatrixSpec` and `SharedReverseSpec` that exist pass without a change.
- [ ] 1.5 Update the manual: the limit "A mark is never an error or a warning" in `collections.adoc`, the paragraph about two super-types in `mapper-structure.adoc`, and the row for two supertypes in `migration.adoc`. Verify with `./gradlew antora --no-configuration-cache`.

## 2. Full verification

- [ ] 2.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 2.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
