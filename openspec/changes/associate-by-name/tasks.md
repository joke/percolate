# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Write each compile test first and verify that it fails.

## 1. The implicit source

- [ ] 1.1 Use only the single `LOCAL` input as the source of a return value or an element without a binding (design D1). Verify with unit specs for `SourceCandidates` with no, one and two `LOCAL` inputs and with an `INHERITED` input. Replace the spec that expects the first of two parameters.
- [ ] 1.2 Offer only the types of `LOCAL` inputs and of discovered sources to grounding. Verify with a unit spec, and with a compile test for a list method with an ambient list.
- [ ] 1.3 Add compile tests for each scenario of "A single mapped input is the implicit source of a return value" and of the delta for `ambient-parameters`. Verify that they pass, and that the integration suites of `processor`, `strategies-builtin`, `reactor` and `reactor-blocking` pass without a change to a fixture.

## 2. A directive without a target

- [ ] 2.1 Give `Map.target()` an empty default, bind the return value if the member is not written (design D2), and update the Javadoc. Verify with unit specs for `MapDirectiveReader`, and with a compile test that both forms generate the same code.
- [ ] 2.2 Name the return value in the duplicate error for an empty target path. Verify with a compile test for the text and the position.
- [ ] 2.3 Document the form on the page for the `@Map` annotation, with a compiled fixture. Verify that its example spec passes.

## 3. The errors

- [ ] 3.1 Record the refusal for a missing source at each demand of the return location (design D3). Verify with unit specs, and with compile tests for a scalar, a list, only an ambient parameter, and a constant return value.
- [ ] 3.2 Change the text of `SelfCallConstraint` (design D4). Verify with compile tests for a scalar with an ambient parameter and for a list. Update the specs that assert the old text.

## 4. Documentation

- [ ] 4.1 Update the section for multiple parameters in `mapper-structure.adoc` and the page for `@Ambient`, with compiled fixtures. Correct the tip that an ambient parameter "is not special-cased out of ordinary sourcing". Verify that the example specs and the Antora build pass.
- [ ] 4.2 Add the migration note for 2.0.0. Verify that its solution is a compiled example.

## 5. Full verification

- [ ] 5.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 5.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for the ambient parameters and for two or more mapped parameters.

## Workflow follow-up

- Archive this change before `select-by-cost-only` starts.
- Update `select-by-cost-only`: remove design D5, task 3.4 and the requirement "Each matching input is offered", and add the correction of the plan extraction for cycles.
- Redesign `make-nullness-explicit` after `select-by-cost-only`, with the reusable work of the branch `wip/make-nullness-explicit`.
