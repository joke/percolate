# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. The behaviour matrix is the target: remove the present outcome from a row when the row reaches its expected outcome. **If a mapping has no clear case in design D1, stop and ask.**

## 1. The matrix first

- [ ] 1.1 Change the expected outcome of `@Nullable A` to `List<C>` to "refused" in all four rows of `AbsenceMatrixSpec` (return value and property, with a present and with a `null` value). State the present outcomes `[C1]` and `[]`. Verify that the matrix passes.
- [ ] 1.2 Add rows for: equal types with a method for a container and for a plain value; `Optional<Optional<A>>`; `@Nullable Optional<A>`; an abstract method that takes a supertype; a chain through `String` (`OffsetDateTime` to `LocalDate` with a `format`); nested lists with three levels. Verify that each expected outcome follows from design D1.
- [ ] 1.3 Correct the rows of `GrowthMatrixSpec` in which a mapper has the default method `C c(A)` and a generated method with the same types, for example `C one(A)`. By design D1 this is an ambiguity in each other method that converts an `A`. Use a pair without a second method for these rows, and add one row that expects the ambiguity. Add a row for a non-null method with a `@Map` and a `@Nullable` twin without one, if it does not exist. Its expected outcome is the call of the non-null method, and today it is refused (review, B29). Verify that the matrix passes.
- [ ] 1.4 Add a matrix with the same runner to `reactor` and `reactor-blocking`, for `Flux` and `Mono` with each other and with `List`, `Set` and `Optional`. Verify that the rows with a present outcome are recorded.

## 2. The kinds

- [ ] 2.1 Add the kind to a rule, and state it in each strategy (design D3). Verify with the unit specs of the strategies.
- [ ] 2.2 Replace `Container` by the two kinds (design D6), and port all containers. Verify with unit specs for each container, and with a test container of each kind in the test sources.
- [ ] 2.3 Remove `SourceProjection`. Verify with a search that no module names it.

## 3. The structure

- [ ] 3.1 Add the unit that selects the case. Verify with unit specs: one feature for each case, one for each pair of neighbouring cases that both apply, and one for a case that applies and has no solution.
- [ ] 3.2 Restrict the calls of abstract methods (design D4). Verify with the rows of `GrowthMatrixSpec`, and with a unit spec for boxing, widening and a subtype.
- [ ] 3.3 Apply the default after the conversion (design D5). Verify with the rows for `defaultValue` of `AbsenceMatrixSpec`.
- [ ] 3.4 End each built-in chain at a `String`. Verify with the row for `OffsetDateTime`, and with a unit spec for two conversions that meet at `String`.
- [ ] 3.5 Remove the weights for methods and containers, the tie-breaks between containers and `Widening`. Verify that all specs pass without them.
- [ ] 3.6 Remove the facts "element" and "below a default" from the key of a goal if no rule reads them. Verify with the unit spec of the key.

## 4. Reactor

- [ ] 4.1 Add the direct rule for `Flux` to a `Mono` of a sequence, and remove the reductions to one value (design D7). Verify with the rows of 1.4 that no route blocks without `reactor-blocking`.

## 5. The integration tests

- [ ] 5.1 Correct each integration test that now fails. For each one, write into design.md if the generated code has the same meaning, if this proposal names the change, or if it is a gap. **Stop and ask for each gap.**
- [ ] 5.2 Verify that no row of a matrix states a present outcome, except the rows for `binding-tree` (a target together with a part of it, a target below a list, `@MapEnum`), for `reactor-correctness`, and for `remaining-fixes` (an enum as a property).
- [ ] 5.3 Record the size of the graph for the mappers of `conversion-goals` task 4.3 in design.md.

## 6. Documentation

- [ ] 6.1 Add a page for the structure rule with the cases and one compiled example for each. Replace `toAllTags` and `toRoster` in `TeamMapper`. Verify with the example specs.
- [ ] 6.2 Add one row to the migration page for each **BREAKING** item of the proposal, the silent change first. Verify with a compiled example for each replacement.
- [ ] 6.3 Correct the pages for authors of strategies: kinds, sequences and presence types. Verify with the example specs and the Antora build.

## 7. Full verification

- [ ] 7.1 Search `openspec/specs` for requirements that contradict `mapping-structure`, and add them to the delta. Verify with `openspec validate structure-by-type`.
- [ ] 7.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 7.3 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer.
