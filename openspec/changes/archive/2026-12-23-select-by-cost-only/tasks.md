# Tasks

Start only after `associate-by-name` is archived. Load the convention skills and `percolate-testing-conventions` before you write code. Write each compile test first and verify that it fails.

## 1. Find all ties

- [x] 1.1 Repeat the count of equal lowest costs from design.md on the current code, also for the unit fixtures and `percolate-smoke`. Include a test mapper with a user method and a built-in conversion for the same types. Record each new tie in design.md. **Stop and ask if a tie between built-in strategies has no clear winner.**

## 2. The extraction

- [x] 2.1 Replace the recursion in `ExtractedPlan` with the algorithm of design D7. Verify with unit specs for a cycle in both orders, a cycle without a leaf, an operation that uses one value two times, and a child scope. Verify that the generated code of all fixtures does not change.

## 3. Defaults and priority

- [x] 3.1 Bind a default as an argument (design D4). Verify with unit specs for `MapDirectiveReader` and `NullnessCrossing`, and with compile tests in marked and unmarked code for: a nullable source, an `Optional`, a conversion before and after the default, a primitive target, a return value, and a default together with `format`.
- [x] 3.2 Verify with compile tests that no error for a default contains the internal name of the argument: a value that cannot be converted, two directives for one target, and a `format` without an effect.
- [x] 3.3 Offer `requireNonNull` only one time. Verify with a unit spec and the existing compile tests for nullness.
- [x] 3.4 Remove `priority()` from the SPI, from `NullnessCrossing` and from the sort in `ProcessorModule`. Verify with a compile test that a reversed strategy list gives the same generated code.

## 4. Origin and identity

- [x] 4.1 Add the origin to the receiver of a used type and to `Cost` (design D1 and D2). Verify with unit specs for the order of the components, and verify that a shorter route through a used type wins over a longer own route.
- [x] 4.2 Add the call target to the signature in `SpecDeduplicator`, and land an identical operation only one time. Verify with a unit spec that a repeated accessor gives one operation.
- [x] 4.3 Refuse an equal used method as the body of an abstract method (design D6). Verify with the existing `used-mappers` compile tests.
- [x] 4.4 Remove `applyPrecedence`. Verify that the specs for the precedence of used types pass, and that a safe used method wins over an own method with a `@Nullable` result for a non-null target.

## 5. The error

- [x] 5.1 Set the weights for the ties of design D8, and add the strategy `StreamOf` and the direct step between a text and an `Instant`. Verify that the generated code of the fixtures changes only as design D8 says.
- [x] 5.2 Collect the ties of the selected plan in `ExtractedPlan` and remove the comparison by `getSeq()`. Verify with unit specs for a tie in the plan, a tie outside the plan, a tie in a child scope, and a producer that needs the value itself.
- [x] 5.3 Add the validation stage and its message (design D5). Verify with compile tests for two own methods in both orders, two methods of one used type, and a method without a plan.

## 6. Documentation

- [x] 6.1 Update the pages for conversion methods, used mappers and defaults, `spi/README.md`, and the migration section. Verify that the example specs and the Antora build pass.
- [x] 6.2 Correct the Purpose paragraphs of the main specs `plan-extraction` and `default-values`, because a delta cannot change them. Verify with a search for `tie-break` and `priority()` in `openspec/specs`.

## 7. Full verification

- [x] 7.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 7.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for the ambiguity error and for `priority()`.

## Workflow follow-up

- Archive this change before `make-nullness-explicit` starts.
- `add-using-method` uses the same form of an argument (its design D1). Use one shared concept for both.
