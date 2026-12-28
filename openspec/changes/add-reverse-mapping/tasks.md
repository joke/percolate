# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec, matrix row or compile test first, and verify that it fails.

## 1. The declaration and its selection

- [x] 1.1 Add `@Reverse` to `annotations`, with an optional name and Javadoc. Verify with `./gradlew :annotations:check --no-configuration-cache`.
- [x] 1.2 Add `DirectiveSink.reverse`, collect it in `DirectiveSinkImpl`, and count it in `declaresMapping` and in `SharedSignatures` (design D1, D5). Verify with unit specs, and with compile tests for a `default` method with `@Reverse` and for two supertypes that differ only in it.
- [x] 1.3 Add the built-in reader for `@Reverse`. Verify with unit specs for a written and a missing name.
- [x] 1.4 Select the first method (design D5). Verify with compile tests each scenario of "The first method is a candidate", and a second reverse declaration for one method.

## 2. The derived lines

- [x] 2.1 Add the statement for the reverse and the slot to `DirectiveInput` (design D2). Verify with unit specs.
- [x] 2.2 State the reverse of `format`, `zone` and `defaultValue` in the reader of `@Map`. Verify with unit specs.
- [x] 2.3 Derive the binds and their inputs (design D3). Verify with compile tests each scenario of "A line with a source is exchanged" and of "A method declares that it is a reverse".
- [x] 2.4 Report the lines that cannot be exchanged, and let own declarations win. Verify with compile tests each scenario of "A line that cannot be exchanged is an error", "An own declaration wins" (the constant) and of the requirement of `directive-reading` about options.
- [x] 2.5 Report a first method with branches or `over`, and keep levels and ambient names out. Verify with compile tests each scenario of "Some declarations cannot be reversed".

## 3. Equal names, ignored properties and enums

- [x] 3.1 Derive the fills with their excluded names (design D4). Verify with compile tests each scenario of "A mapping of equal names is reversed", also with a constant, an ignored target and a nested target.
- [x] 3.2 Add the lenient ignored source. Verify with compile tests each scenario of "An ignored target is an ignored source" and the two scenarios of the constant and the ambient value with the level `ERROR`.
- [x] 3.3 State the reverse of `@MapEnum` in its reader (design D2). Verify with unit specs and with compile tests each scenario of "Enum entries are exchanged" and the own enum entry.
- [x] 3.4 Verify with a compile test that the declarations of a third-party reader are reversed.

## 4. The manual

- [x] 4.1 Add example mappers with a spec that runs them in both directions. Verify that the spec checks each value.
- [x] 4.2 Write the page about `@Reverse`, put it into the navigation, refer to it from the introduction and the `README.md`, and describe the new SPI entries on the page for extensions. Verify against each scenario of the new requirement of `user-manual`, and that the Antora build passes.

## 5. Full verification

- [ ] 5.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 5.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
