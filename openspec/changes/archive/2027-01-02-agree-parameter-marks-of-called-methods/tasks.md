# Tasks

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. One entry per candidate

- [x] 1.1 Write a compile test for the scenario of `callable-method-discovery`, for both orders in `uses`, with a component model with injection. Verify that both orders fail before 1.2, and commit it together with 1.2.
- [x] 1.2 Give `IndexCallableMethods` the parameters of each `CandidateDescriptor` (design D4). Verify with `CallableMethodFilterSpec` and `IndexCallableMethodsSpec`: two candidates with an equal method and different receivers have different parameter types. Verify that the test of 1.1 passes.

## 2. The marks of a parameter

- [x] 2.1 Write a compile test for each scenario of `collection-modifiability`. Run each case with a difference for both orders of the names. Where possible, run the mapper with a method that changes its argument, and do not only compare the generated code. Verify that the cases with a difference fail for one order before 2.2, and commit them together with it.
- [x] 2.2 Give `CallParameters.of` all declarations of the method (design D3), and combine the marks (design D2). Verify with `CallParametersSpec`: one row for each row of the table in D2, one for a mark at a part, and one for a method with one declaration. Verify with `CallableMethodFilterSpec` that only declarations with the same receiver are given.
- [x] 2.3 Verify that `SharedModifiabilityMatrixSpec`, `UnmodifiableMatrixSpec`, `InheritedMethodMatrixSpec` and `NamedMethodMatrixSpec` pass without a change.
- [x] 2.4 Add the rule to the limits in the section about modifiability in `collections.adoc`. Verify with `./gradlew antora --no-configuration-cache`.

## 3. Full verification

- [x] 3.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 3.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
