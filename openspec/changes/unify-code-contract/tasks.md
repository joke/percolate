# Tasks

> Start only after `split-extension-roles` is archived. Check the names of design D6 first, because that change is not complete while this plan is written.

## 1. Preparation

- [x] 1.1 Generate the examples of `strategies-builtin`, `reactor` and `reactor-blocking`, and keep a copy of the generated classes outside of the repository. Verify that the copy is not empty.
- [x] 1.2 Write compile tests for the three errors of the proposal: a parameter `collected`, an own container with a diamond in a nested mapping, and an own rule with a body in an expression. Verify that each one fails for the reason that the proposal gives. Commit them together with group 2, so that each commit is green.

## 2. The contract

The tasks of this group are one commit, because the code does not compile between them.

- [x] 2.1 Replace the 13 types in `spi` by `Codegen`, `CodeContext` and `Body` (design D1, D3). Verify with unit specs for the three forms, and that `after` keeps the form and changes only `value()`.
- [x] 2.2 Change `Rule`, `Premise`, `Read`, `ConversionStep`, `Sequence`, `Presence` and `TextForm` (design D2, D4). Verify with their specs, with one feature for each default of `Presence`.
- [x] 2.3 Add `StepCode` and `StepBody` to the engine, and remove the old contexts, `EntryExpression` and `BranchStatements` (design D5). Verify with unit specs for each question of the context, for a value and a body that are asked two times, and for the two helper methods.
- [x] 2.4 Remove the lists of types from `ExpressionTypes` and use the form (design D3). Verify that no name of a type is left in the class.
- [x] 2.5 Port all extensions and test fixtures, and remove each call with an empty `CodeBlock` (design D2). Verify with their specs, with a search for `CodeBlock.of("")`, and that the tests of 1.2 pass.
- [x] 2.6 Compare the generated examples with the copy of 1.1. Verify that there is no difference. A difference is an error of the port, and not a new expected result.

## 3. Checks

- [x] 3.1 Refuse two premises with one name in `Rule.of` (design D4). Verify with a unit spec, and with a compile test that the error names the extension and the step.
- [x] 3.2 Give the errors for an unknown premise, and for `value()` and `body()` without exactly one premise (design D4). Verify with unit specs for each text, and with a compile test for one of them.
- [x] 3.3 Give a helper method without bodies its own names (design D5). Verify with a compile test with an own conversion that gives statements and asks for the name `source`, below the return value.
- [x] 3.4 Add a compile test with `-Xlint:cast -Werror` for a modifiable and an unmodifiable list, a set, a map and an own container inside of an `Optional` in a list. Verify that it passes.

## 4. The documentation

- [x] 4.1 Add the part about generated code to the page for authors, with the delta of `user-manual`, and correct the parts about containers and text forms. Each example is a compiled source. Verify with the Antora build.
- [x] 4.2 Add each row of the table in design D1 to the migration page, before and after, and the new operations of a container and of a text form. Verify that the page names each removed type and each removed factory of `Rule`.
- [x] 4.3 Correct the Javadoc in `spi` that names an old type, such as in `MemberRequest` and `SwitchStyle`. Verify with a search for the removed names in all modules. Only the migration page and `CHANGELOG.md` can contain them.

## 5. Full verification

- [x] 5.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 5.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
- A delta cannot change the purpose of a spec. Correct the purpose of `container-codegen-spi` directly, because it says that the strategies take a `CodeBlock` from the container.
