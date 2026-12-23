# Tasks

Start only after `make-nullness-explicit` is archived. Load the convention skills and `percolate-testing-conventions` before you write code. Write each compile test first and verify that it fails.

## 1. Find all ties

- [ ] 1.1 Count the equal lowest costs in the plans of all compiled mappers, including `reactor`, `reactor-blocking` and `percolate-smoke`. Include a test mapper with a user method and a built-in conversion for the same types. Record the ties in design.md. **Stop and ask if a tie between built-in strategies has no clear winner.**

## 2. Cost

- [ ] 2.1 Add the component for used declarations to `Cost`, and fill it from the consumed inputs. Verify with unit specs for the order of the components, and with a compile test for a default with an unmarked source, with and without a conversion.
- [ ] 2.2 Add the origin to the receiver of a used type and to `Cost`. Verify with unit specs, and verify that a shorter route through a used type wins over a longer own route.
- [ ] 2.3 Remove `priority()` from the SPI, from `NullnessCrossing` and from the sort in `ProcessorModule`. Verify with a compile test that a reversed strategy list gives the same generated code.

## 3. No selection before the cost

- [ ] 3.1 Add the call target to the signature in `SpecDeduplicator`, and land an identical operation only one time. Verify with a unit spec that a repeated accessor gives one operation.
- [ ] 3.2 Refuse an equal used method as the body of an abstract method (design D6). Verify with the existing `used-mappers` compile tests.
- [ ] 3.3 Remove `applyPrecedence`. Verify that the specs for the precedence of used types pass, and that a safe used method wins over an own method with a `@Nullable` result for a non-null target.
- [ ] 3.4 Land one operation for each matching input. Verify with unit specs for one, two and no matching inputs.

## 4. The error

- [ ] 4.1 Collect the ties of the selected plan in `ExtractedPlan` and remove the comparison by `getSeq()`. Verify with unit specs for a tie in the plan, a tie outside the plan and a tie in a child scope.
- [ ] 4.2 Add the validation stage and its message (design D4). Verify with compile tests for two own methods in both orders, two methods of one used type, two parameters, and a method without a plan.

## 5. Documentation

- [ ] 5.1 Update the pages for conversion methods, used mappers and multi-parameter methods, `spi/README.md`, and the migration section. Verify that the example specs and the Antora build pass.
- [ ] 5.2 Correct the Purpose paragraph of the main spec `plan-extraction`, because a delta cannot change it. Verify with a search for `tie-break` and `priority()` in `openspec/specs`.

## 6. Full verification

- [ ] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for the ambiguity error and for `priority()`.

## Workflow follow-up

- Archive this change before `add-using-method` starts.
