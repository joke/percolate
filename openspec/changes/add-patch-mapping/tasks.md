# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec, matrix row or compile test first, and verify that it fails.

## 1. The declaration

- [x] 1.1 Add `over` to `@MapAll` with its Javadoc, and add the path to `DirectiveSink.bindAll` and to `Fill` (design D1). Adapt all callers. Verify that all existing specs pass, and that no result is different for a `@MapAll` without an `over`.
- [x] 1.2 Read `over` in `MapAllDirectiveReader`, and refuse an empty text. Verify with unit specs for a written, a missing and an empty `over`, each with and without a `source`.
- [x] 1.3 Put the path into the text of `SharedSignatures`. Verify with a compile test for two supertypes that differ only in `over`, and with unit specs of `SharedSignatures` and `DirectiveSinkImpl`.
- [x] 1.4 Correct the page for extensions, which describes `bindAll`. Verify that the example for a third-party reader compiles.

## 2. The selection of the object

- [x] 2.1 Let a mapping supply a property from its source, else from `over` (design D2). Verify with matrix rows for each scenario of "One object is laid over a second one" and for each form of construction, and with a twin row that has one `@Map` for each property.
- [x] 2.2 Verify with matrix rows each scenario of "An explicit declaration wins over both objects", and the two parameters in the opposite order.
- [x] 2.3 Check the path at `over`. Verify with compile tests for each scenario of "The second object is a path".
- [x] 2.4 Report a member of the source that cannot be read, if `over` has the property (design D3). Verify with compile tests for a private field, for a package-private accessor in a different package, and for an explicit `@Map` that resolves the error.
- [x] 2.5 Verify with a compile test that percolate waits for an accessor that a second processor adds in a later round, and that the value then comes from the patch.
- [x] 2.6 Report an `over` without an effect (design D5). Verify with compile tests for each scenario of "A second object without an effect is an error", and that a wrong declaration of the same method gives no second error.
- [x] 2.7 Extend the text for a duplicate. Verify with compile tests for the new scenarios of "Two sources for one property are an error", and for two mappings with the same `over`.

## 3. The check of the source

- [x] 3.1 Check the object that is laid over a second one at each level (design D4). Verify with compile tests for each scenario of "A value of a patch is never lost", with the level from the method, the mapper and the option.
- [x] 3.2 Check the object at `over`, and leave out its replaced properties. Verify with compile tests for each scenario of "A replaced value is not reported" and for "The object below a patch".
- [x] 3.3 Verify with compile tests one object that has more than one role: the source of two mappings of which one has an `over`, and an object that is the `over` of one mapping and the source of a different one.
- [x] 3.4 Verify that the proposal of each new or changed message compiles if it is copied into the mapper, and that all existing rows for unmapped properties stay the same.

## 4. The manual

- [ ] 4.1 Add the mappers for each case of design D6 with a spec that runs them. Verify that the spec checks each value that comes from the patch and each value that stays.
- [ ] 4.2 Write the page "Merging a change into an object" with its tables, sections and limits, and put it into the navigation. Verify it against each scenario of the two new requirements of `user-manual`. Take each text of an error on the page from a compile test.
- [ ] 4.3 Describe `over` on the page for `@MapAll`, and refer to the new page from its section about two sources. Describe the check of a patch on the page for unmapped properties. Add the feature to the introduction and to the `README.md`. Verify that no page says that a `@Map` is the only way to resolve a property with two sources.
- [ ] 4.4 Verify that the example specs and the Antora build pass, and that each link to the new page works.

## 5. Full verification

- [ ] 5.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 5.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
