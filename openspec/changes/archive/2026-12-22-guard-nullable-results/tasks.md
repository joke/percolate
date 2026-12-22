# Tasks

Continue only when `bind-only-the-declared-source` and `refuse-endless-self-calls` are complete. Then rebase this work on them.

## 1. Element nullness

Do this group first. Without it, the gate in group 2 changes `Optional` and `List<@Nullable B>` incorrectly.

- [x] 1.1 Add `elementNullness` to `ProduceDemand`, implement it in `DemandView`, and give it the type that declares the mapper method. Complete the demand fakes in the test sources. Verify with unit specs for a method scope and for a nested child scope.
- [x] 1.2 Use `elementNullness` in `StreamMap`, and `wrapNullness()` in `Container.mapPresence`. Verify with unit specs that `Optional` declares a `NULLABLE` target element and that a default container declares `NON_NULL`.

## 2. Gate and crossing

- [x] 2.1 Add compile tests in `strategies-builtin` for a `@Nullable` conversion result: a non-null slot, a non-null mapper return value, a primitive slot, a nullable slot, and a method of a used mapper. Verify that the four non-null cases fail before the fix.
- [x] 2.2 Add compile tests for a `defaultValue` on a `@Nullable` conversion result, and for a nullable and a non-null method that compete in both declaration orders. Verify that they fail before the fix.
- [x] 2.3 Add compile tests for elements: `List<B>`, `List<@Nullable B>`, a list in code without null marking, and `Optional<B>`. Verify that only `List<B>` fails before the fix.
- [x] 2.4 Refuse a `NULLABLE` result for a `NON_NULL` demand in the expansion driver. Offer the crossing forms with a produced input after the current forms, as in design D2. Verify that the tests from 2.1 to 2.3 pass.
- [x] 2.5 Verify with a compile test that an `Optional` source with a default still renders only `orElse`. Verify that `MapAnnotationDocExampleSpec` passes without a change.
- [x] 2.6 Correct the compile test in `reactor` for a `@Nullable` conversion result in `Flux<B>`. It must expect that the `Flux` leaves out the `null` result, and that the mapper does not call itself. Add the same test for `List<B> map(List<A>)` in `strategies-builtin`.
- [x] 2.7 Update the strict mocks in `ExpandStageDriverOrchestrationSpec` and `NullnessCrossingSpec`. Verify that the unit specs of all modules pass.

## 3. Documentation and cost

- [x] 3.1 Add conversion results, defaults and elements to `defaults-and-nullness.adoc`, with a compiled example and generated output. State that a list or a `Flux` of non-null elements leaves out `null` results. Verify that the example spec passes and that the Antora build succeeds.
- [x] 3.2 Update the page for strategy authors and `spi/README.md` where they describe the produce demand or the declared result nullness. Verify that they state that the engine honours the declared nullness.
- [x] 3.3 Compare the graph size and the compile time of the largest example mapper before and after the change. Record the numbers in `design.md`. Stop and ask if the compile time increases by more than 20 percent.

## 4. Full verification

- [x] 4.1 Run `./gradlew check --no-configuration-cache` and verify that it passes without violations. NEVER continue if there are violations.
- [x] 4.2 Commit the completed work with `/commit-commands:commit`. Use a `fix!` type with a `BREAKING CHANGE` footer that names the new exceptions and the shorter lists. Verify that the commit is signed off.

## Workflow follow-up

- Archive the change after the review requirements of the project are satisfied.
