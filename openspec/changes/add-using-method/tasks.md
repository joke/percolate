# Tasks

Start only after `make-nullness-explicit` is archived. Load the convention skills and `percolate-testing-conventions` before you write code. Write each compile test first and verify that it fails.

## 1. The named call

- [ ] 1.1 Add `CallableMethods.named(String)` and implement it in the index. Verify with unit specs for overloads, used types and an unknown name.
- [ ] 1.2 Add `using` to `@Map`, the two bindings in `MapDirectiveReader`, and the strategy (design D1 to D3). Verify with compile tests for equal types, two equal methods, conversions before and after the call, a used type, an inherited method, overloads and an `@Ambient` parameter.
- [ ] 1.3 Add the offer that skips `null` (design D4). Verify with compile tests for a nullable source with a nullable target, with a non-null target, with a `defaultValue`, and with a method that accepts `null`. **Stop and ask if design D4 does not hold.**
- [ ] 1.4 Verify with compile tests that `format` and `zone` apply to the argument, and that an option without an effect is reported.
- [ ] 1.5 Verify with compile tests that a list method works, and that constructor, builder and setter assembly never use the argument.

## 2. Recursion

- [ ] 2.1 Let `SelfCallConstraint` read the source of the argument (design D5). Verify with compile tests for recursion on a part and for a call on the whole parameter.
- [ ] 2.2 Let `ValidateMethodCyclesStage` read the source of the argument. Verify with compile tests for a valid recursion through a list method and for two methods that name each other.

## 3. Errors

- [ ] 3.1 Reject `using` without a source, with a `constant`, with an empty name and with a nested target. Verify with specs that the position is the `using` value.
- [ ] 3.2 Report an unknown name, an incorrect number of parameters and incorrect types. Verify with compile tests that the error names the method, that the position is the `using` value, and that no text contains the internal name of the argument.
- [ ] 3.3 Name `using` as a solution in the ambiguity error. Verify with the compile test of that error.

## 4. Documentation

- [ ] 4.1 Document `using` on the pages for conversion methods, `@Map`, used mappers and collections, in the Javadoc of `@Map`, and in `spi/README.md`. Verify that the example specs and the Antora build pass.

## 5. Full verification

- [ ] 5.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 5.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for `CallableMethods`.

## Workflow follow-up

- Archive this change after verification.
