# Tasks

Implement `add-map-conversion` first. Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec, matrix row or compile test first, and verify that it fails.

## 1. The default

- [x] 1.1 Add the matrix rows that change a result without a mark: a copy, a conversion and one wrapped value, for each type of the spec, and the order of a `Set`. Verify that exactly the rows for one wrapped value and for the order fail, and correct the design if others fail.
- [x] 1.2 Give `Sequence.wrap` and `Sequence.copy` the complete target (design D5), and correct the page for extensions. Verify that all containers compile and that no test has a different result.
- [x] 1.3 Use the new forms for a `List` and a `Set` (design D4), with one helper for the type argument that `MapMapping` also uses. Verify with compile tests with `-Xlint:all -Werror` and the level 11: a list in an `Optional` in a list, a wildcard in the target, an array as the element, a `null` element.
- [x] 1.4 Correct the casts in `ExpressionTypes` for one value in a list. Verify with a compile test for each place of a type, with and without `percolate.locals.var`.
- [x] 1.5 Correct the generated examples of the manual and the specs that compare the text of the code. Verify that all rows of 1.1 pass, that each other matrix row has the same result as before, and that the Antora build passes.
- [x] 1.6 Commit this group with `/commit-commands:commit`, signed off. Verify that `./gradlew check --no-configuration-cache` passes for it.

## 2. The mark

- [ ] 2.1 Add the mark to `TypeUse` with its Javadoc, and the question if two marks agree (design D1, D3). Verify with unit specs for the default, for `withNullness`, and that equality and the text ignore the mark.
- [ ] 2.2 Read the mark by the simple name (design D6). Verify with unit specs for each name, for an annotation of the type and of the member, for a type variable, for a part, and for a contradiction.
- [ ] 2.3 Carry the mark through `Supertypes` and `MemberReader`. Verify with unit specs for a subtype, a type argument and a captured wildcard. Search for each other place that creates a `TypeUse`, and verify each of them.
- [ ] 2.4 Add the marks to `GoalKey` (design D2). Verify with a compile test that a target with a marked and an unmarked property from one source gets two different lists, also if only an inner list has the mark.

## 3. The behaviour

- [ ] 3.1 Wrap in `CollectionContainer`, `ContainerCopies` and `MapMapping` (design D5). Verify with the matrix rows for a marked target, and with a compile test for each map interface with and without a wrapper.
- [ ] 3.2 Pass on an unmodifiable source (design D3). Verify with rows for each combination of a source and a target: no mark, unmodifiable, view.
- [ ] 3.3 Map each element if the marks of the parts do not agree (design D3). Verify with rows for a list in a list, a list in a map, and a class with a type argument, which stays as it is.
- [ ] 3.4 Correct the casts for a wrapped copy. Verify with compile tests with `-Xlint:all -Werror` at each place of a type.
- [ ] 3.5 Verify with compile tests each scenario of "A mark never refuses a mapping", and that no diagnostic is reported.
- [ ] 3.6 Correct the short forms of `CollectList` and `BlockingFlux`. Verify with tests that run each scenario of `reactor-containers`, and that a list from `collectList` can be changed.

## 4. Documentation

- [ ] 4.1 Add the part about modifiable and unmodifiable collections to the page for collections, with the names, the table and a compiled example. Verify that it names each limit of the spec, and that the example specs and the Antora build pass.
- [ ] 4.2 Correct the other pages: the table of the copies, the cases in `structure.adoc`, the warning about unmodifiable lists on the migration page, and the page for Reactor. Add the migration of a type that already has such an annotation. Verify with a search for "copy" and "unmodifiable" that no page contradicts the table.

## 5. Full verification

- [ ] 5.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 5.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for a type that already has such an annotation. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive `add-map-conversion` before this change, so that the deltas apply to the correct text.
- Archive this change after verification.
