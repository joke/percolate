# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. **The behaviour stays: if an integration test or a row of the behaviour matrix changes and design D8 does not name it, stop and ask.** If a decision of the design does not hold, stop and ask.

## 1. Before the replacement

- [x] 1.1 Correct the fixture `Customer` in `AmbientDiagnosticsNegativeSpec` (it has no `getAddress()`), and replace the two expectations with `elem[...]` in `SharedElementScopeSpec` by the generated code. Verify that both specs pass with the present engine.
- [x] 1.2 Add an integration test for a default whose literal needs a method of the author, with an equal route after the conversion. Verify that it passes with the present engine.
- [x] 1.3 Copy the jars of the present state to a directory outside the repository, and write the comparison script of design D8 there. Use at least 500 fixed mappers from the review. Verify that the script reports no difference for the present jars against themselves.

## 2. The SPI

- [ ] 2.1 Add the goal, the rule, the premises, the read step and the refusal of design D1 to `spi`, and change `ExpansionStrategy` to the two questions of `expansion-strategy-spi`. Verify with unit specs for the factories and for a negative weight.
- [ ] 2.2 Port the strategies of `strategies-builtin`. Verify with their unit specs, which mock the goal.
- [ ] 2.3 Port `reactor` and `reactor-blocking`, and the strategies in test sources. Verify with their unit specs.
- [ ] 2.4 Remove the type variables, port selectors, child scope specifications, constraints and dead helpers from `spi`. Verify with a search that no module names them.

## 3. The engine

- [ ] 3.1 Build the tree of the declared bindings of a method, and the goal of its return value. Verify with unit specs for no directive, one path, nested targets, and more than one parameter.
- [ ] 3.2 Add the key of a goal (design D2) and the table. Verify with a unit spec for each fact of the key: two goals that differ only in this fact are different, and two equal goals at two places are one.
- [ ] 3.3 Add the search (design D3) and the limit (design D4). Verify with unit specs for each premise, for the first two cases of the table in design D7, and for a strategy that asks for a deeper type each time.
- [ ] 3.4 Let the present cost algorithm work on goals and rules, with the strategy in the identity of a rule (design D6). Verify with its unit specs, and with the case "two strategies with the same label, types and cost".
- [ ] 3.5 Keep the rules for a self-call, for an equal method in a used type, and for a cycle of methods. Verify with the scenarios of `conversion-goals`.
- [ ] 3.6 Generate the code from the selected rules. Verify with unit specs, and then with all integration tests.
- [ ] 3.7 Report unused options, missing plans, ambiguities and cycles from the goals, and calculate the place (design D5). Verify with the specs that check texts.
- [ ] 3.8 Write the two debug views. Verify with the specs of `graph-debug-output`.
- [ ] 3.9 Delete the old engine and its specs. Before you delete a spec, verify that each behaviour that it checks has a case in a new spec.

## 4. The proof

- [ ] 4.1 Run the comparison script with the new jars. Verify that only mappers with ignored `@Map` lines have different code. Record the result in design.md.
- [ ] 4.2 Remove the present outcome from the three rows of `DeclarationMatrixSpec` that this change corrects: the exchanged properties, the copy with a constant, and a target together with a part of it (in this row the constructor has a property without a source). Verify that the matrix passes and that no other row changed.
- [ ] 4.3 Record the size of the graph for `TeamMapper`, five nested lists and 60 properties in design.md. Verify that no number is larger than today, except five nested lists with `percolate.nullness.default=nullable`.

## 5. Documentation and specifications

- [ ] 5.1 Write the pages for authors of strategies new, with compiled examples, and add the migration section. Verify with the example specs and the Antora build.
- [ ] 5.2 Search `openspec/specs` for names of the old engine and the old SPI (`Value`, `Location`, `Scope`, `Port`, `OperationSpec`, `Applier`). `SourceProjection` and `Container` stay until `structure-by-type`. Known specs are `ambient-parameters`, `builder-assembly`, `setter-assembly`, `builtin-strategy-unit-tests`, `callable-method-discovery`, `code-generation`, `container-expansion`, `directive-options`, `directive-reading`, `mapping-discovery`, `module-boundaries`, `processor` and `reactor-containers`. Correct them with an addition to the delta of this change. Correct Purpose paragraphs by hand. Verify with `openspec validate conversion-goals`.

- [ ] 5.3 Delete the three code blocks, and the empty lines before and after them, in the requirement "A mapper method may declare any number of parameters" of `openspec/specs/graph-expansion/spec.md`. Without this, the archive command cannot retire the file. Verify with `openspec archive` in a copy of the directory `openspec`.

## 6. Full verification

- [ ] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.2 Commit with `/commit-commands:commit`, signed off, as `refactor!` with a `BREAKING CHANGE` footer for the SPI.
