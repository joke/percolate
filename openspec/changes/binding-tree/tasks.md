# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. The earlier changes of the branch replace most of the engine. Before you start, compare this plan with the code, and correct it where a name or a rule is different.

## 1. The matrix first

- [x] 1.1 Add a matrix for construction: record, record with a second constructor, class with one constructor, constructor with setters, bean, chained setters, the four builder conventions, a Lombok builder, and an interface with a builder. Each one with all properties, with a forgotten property, and with `@Unset`. Verify that the rows with a present outcome are recorded.
- [x] 1.2 Add rows to `DeclarationMatrixSpec` for a path after an `Optional`, a path into a sequence as a source and as a target, and `@Unset` for an unknown, a required and a supplied property. Verify that the matrix passes.

## 2. The shape of a type

- [ ] 2.1 Add the question for the shape to the SPI, and answer it for builders, records, constructors and setters (design D2). Verify with unit specs for each form, and for each pair of forms that both apply.
- [ ] 2.2 Remove the competition of the assemblies and `percolate.construction.preference`. Verify with the matrix of 1.1 that an additional `@Map` never changes the form.

## 3. The tree

- [ ] 3.1 Resolve source paths against the properties of the source types, and target paths against the shape. Verify with unit specs for an unknown first segment, an unknown later segment, an `Optional` and a nullable step.
- [ ] 3.2 Report contradictions (requirement "Contradictions are errors"). Verify with unit specs and with the rows of `DeclarationMatrixSpec`.
- [ ] 3.3 Add `@Unset` and the check for completeness (design D3). Verify with the matrix of 1.1.
- [ ] 3.4 Check `@MapEnum` against both enums and against its method. Verify with the rows of `DeclarationMatrixSpec`.

## 4. Errors

- [ ] 4.1 Keep the position of an error over the rounds, and report the errors of all methods (design D5 and D6). Verify with compile tests: two broken methods with two broken properties each give four errors at their methods.
- [ ] 4.2 Remove the generic second error. Verify with a compile test that a misspelled source gives exactly one error.
- [ ] 4.3 Write the texts of the requirement "An error uses the words of the author". Verify with one compile test for each text, and with a search that no text contains "port", "scope", "graph", "producer", "plan" or "tgt".
- [ ] 4.4 Verify with a compile test that a mapper of a Lombok class in the same module compiles, and that a misspelled name in it is reported one time.

## 5. Documentation

- [ ] 5.1 Write the page for construction and `@Unset`, correct the first example of the manual (it has no `@Map` and does not compile), and remove the switch. Add the rows to the migration page. Verify with the example specs and the Antora build.

- [ ] 5.2 Search `openspec/specs` for the subset rule, for ranks of construction forms and for `construction.preference`, and add contradictions to the delta. Correct Purpose paragraphs by hand. Verify with `openspec validate binding-tree`.

## 6. Full verification

- [ ] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer.
