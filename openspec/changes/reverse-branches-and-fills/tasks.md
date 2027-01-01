# Tasks

> Start only after the decision that this change is necessary, and after `organize-spi-packages` is archived, because that change moves the same files.

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. The branches

- [ ] 1.1 Add a third-party annotation and its reader to the test sources of `strategies-builtin`. It declares a branch with the key of `@MapSubtype`, and its members select the statement: a replacement with exchanged classes, dropped, refused with a reason, or none. Verify with a compile test that the annotation works as `@MapSubtype` does on a method without a reverse.
- [ ] 1.2 Write compile tests for the scenarios of the spec "A reader states what a branch becomes in a reverse". Verify that they fail before 1.3, and commit them together with it.
- [ ] 1.3 Add `BranchReversal` and the branches in `Derived`, and use both in `ReverseDerivation` (design D1, D2). Verify with `BranchReversalSpec` for each of the four cases and for two equal reasons, with `ReverseDerivationSpec` for the order of the merged branches, and with the tests of 1.2.
- [ ] 1.4 State the reason in `MapSubtypeDirectiveReader` (design D3), and change the expected text in `ReverseErrorSpec`. Verify that a reverse of a method with two `@MapSubtype` gives one error, also if the reverse method has an own `@MapSubtype`.
- [ ] 1.5 Correct the Javadoc of `Reversal` and `DirectiveSink.branch`, and add the branch to "The reverse of a declaration" in `extending.adoc`. Verify with the Antora build in the main directory or in a clone.

## 2. The mapping of equal names

- [ ] 2.1 Change the text in `FillReversal` (design D4). Verify with `FillReversalSpec`, with the expected text in `ReverseErrorSpec`, and with a compile test of a reverse for the third-party annotation `Overlay`, whose error does not contain `@MapAll`.
- [ ] 2.2 Verify with a search that no class with a name that ends in `Reversal` or `Derivation` in `processor` contains the name of an annotation in a text, except for the text about `using` in `BindReversal`, which proposes a `@Map`.

## 3. Full verification

- [ ] 3.1 Verify with `git diff` against the start of the change that only the two expected texts of the design changed, and no expected generated code.
- [ ] 3.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 3.3 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
