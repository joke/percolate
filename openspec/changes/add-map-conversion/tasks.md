# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec, matrix row or compile test first, and verify that it fails.

## 1. The SPI

- [x] 1.1 Give `BranchBody` the name `ScopeBody` and correct its Javadoc (design D2). Verify that no source, test or page contains the old name, and that the unit specs pass.
- [x] 1.2 Add `EntryCodegen` and `EntryRenderContext` with Javadoc, and extend the Javadoc of `Codegen`. Verify that the module `spi` compiles and that its checks pass.
- [x] 1.3 Add the premises for a key and a value, and `Rule.entries` (design D2). Verify with unit specs that both premises are `EACH`, have a scope and have their names, and that the source is the first premise.
- [x] 1.4 Add the warnings of a rule (design D7). Verify with a unit spec that a rule has none by default, and that a text can use the place.
- [x] 1.5 Describe the new form and the warning on the page for extensions, in the table of the kinds and in the part about code. Verify that the Antora build passes.

## 2. The code generation

- [x] 2.1 Let `Locals` declare the variable of a body with a reference that the strategy gives. Verify with a unit spec that a read of the variable gives this reference.
- [x] 2.2 Render a step with an `EntryCodegen` in a class of its own, and call it from `MethodBody` (design D2). Verify with unit specs for bodies without variables, for a body with variables, and for names that are already in use.

- [x] 2.3 Add the stage that reports the warnings of the selected plans (design D7). Verify with unit specs for a step that is used, a step that is not selected, a step in a body, and two equal warnings. Verify with a compile test that the mapper is generated.

## 3. The strategy

- [x] 3.1 Add `MapMapping` and register it (design D1). Verify with unit specs: two maps, a subtype as the source and as the target, a subtype with other type parameters, a raw type on each side, a target that is no map, and a source that is no map.
- [x] 3.2 Add the class that selects how the result is created (design D6). Verify with unit specs for each row of the table of interfaces, for `EnumMap`, for an own class, for an abstract class, for a constructor that is not accessible, and for an unknown interface.
- [x] 3.3 Make the generated form (design D3). Verify with compile tests with `-Xlint:all -Werror` and the level 11 for the scenarios of "Maps can be nested", for a wildcard in the target, for an array as the value and for an `@Ambient` value in the conversion of a value.
- [x] 3.4 Add the matrix rows of the spec. Verify that each row passes, and that the rows for equal types and for a method for the complete map have the same result as before this change.
- [x] 3.5 Add the warnings for the classes of the JDK (design D7). Verify with a compile test for each cell of the table, for a class that is not in the table, and for a method of the author.
- [x] 3.6 Add rows and compile tests for `null` keys, `null` values, a `null` map, and code without null marking. Correct the present specs that expect a refusal only because percolate converted no `Map`. Verify that each other present row stays as it is.

## 4. The errors

- [x] 4.1 Replace the number of elements in `Spot` with the list of parts, and use its text in `RealisationDiagnosticsStage` (design D5). Verify with unit specs that each present text for an element is the same as before.
- [x] 4.2 Verify with compile tests for each scenario of "An error names the key or the value" that there is exactly one error with the correct text.
- [x] 4.3 Extend `Structure.isSaidForSequences` to two maps. Verify with a compile test that a generated method between two maps with a missing conversion gives only the error for the missing conversion.
- [x] 4.4 Verify with a compile test that a difference of only the nullness of a value gives one error that names the target and both types.

## 5. Documentation

- [ ] 5.1 Add the conversion of a map to the page for collections with a compiled example and its generated output. Add the table of the created classes. Say what occurs for equal keys, for a comparator and for a map that refuses `null`, show the method for a merge, and correct the table of the containers. Verify that the example specs and the Antora build pass.
- [ ] 5.2 Correct the other pages: the cases and the first paragraph of `structure.adoc`, the elements in `defaults-and-nullness.adoc`, the row for `Map` on the migration page, and the comment in `SurveyMapper`. Add the chain of two methods to the migration page. Verify with a search for `Map` that no page says that percolate only copies or never converts it.
- [ ] 5.3 Add the feature to the `README.md` if it lists the containers. Verify by reading the list.

## 6. Full verification

- [ ] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for the chain of two methods. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
