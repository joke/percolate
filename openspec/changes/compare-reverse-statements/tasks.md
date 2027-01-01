# Tasks

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. The comparison

- [ ] 1.1 Write compile tests for the new scenarios of the spec. Use the third-party annotation `@Subcase` for the branches, and for the options the two interfaces with `@MapEnum` of the proposal. Run each case with both orders of the names of the interfaces. Verify that they fail before 1.2, and commit them together with it.
- [ ] 1.2 Add `inputText` and `reversalText` to `SharedSignatures`, and use `inputText` in `texts` and `branchTexts` (design D1). Verify with `SharedSignaturesSpec`: one row for each row of the table in D1, one for a different slot, and one for a replacement that has a statement of its own.
- [ ] 1.3 Verify that the tests for two supertypes in `ReverseErrorSpec`, `SubtypeDeclarationSpec`, `MapAllErrorSpec`, `UnmappedDeclarationSpec` and `UsingSpec` pass without a change.
- [ ] 1.4 Add to the row for two supertypes in `migration.adoc` that the reverse of an option counts too. Name the case of `@MapEnum` in a supertype with a type variable. Verify with the Antora build in the main directory or in a clone.

## 2. Full verification

- [ ] 2.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 2.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
