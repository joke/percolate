# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. The earlier changes of the branch replace most of the engine. Before you start, compare this plan with the code, and correct it where a name or a rule is different. Write each row or compile test first and verify that it fails.

## 1. The named call

- [x] 1.1 Add `CallableMethods.named(String)` and implement it in the index. Verify with unit specs for overloads, used types and an unknown name.
- [x] 1.2 Add `using` to `@Map` and to the binding tree, and divide the mapping (design D1 and D2). Verify with rows of the behaviour matrix for equal types, two equal methods, conversions before and after the call, overloads and a list method, and with compile tests for a used type, an inherited method and an `@Ambient` parameter.
- [x] 1.3 Apply absence and the default (design D3). Verify with rows for a present and an absent source, each with a nullable target, a non-null target, a `defaultValue` and a method that accepts `null`.
- [x] 1.4 Verify with compile tests that `format` and `zone` apply to the argument, and that an option without an effect is reported.
- [x] 1.5 Verify with rows that the method gets the list of the source and not a copy (design D4).
- [x] 1.6 Verify with compile tests the recursion on a part, on the complete parameter, and between two methods (design D5).

## 2. Errors

- [x] 2.1 Reject `using` without a source, with a `constant`, with an empty name and with a nested target. Verify with specs for the position and the text.
- [x] 2.2 Report an unknown name, an incorrect number of parameters and incorrect types. Verify with compile tests that the error names the method.
- [x] 2.3 Name `using` as a solution in the ambiguity error. Verify with the compile test of that error.

## 3. Documentation

- [x] 3.1 Document `using` on the pages for conversion methods, `@Map`, used mappers, collections and the structure rule, in the Javadoc of `@Map`, in `spi/README.md`, and in the migration row for methods with equal types. Verify that the example specs and the Antora build pass.

## 4. Full verification

- [ ] 4.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 4.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for `CallableMethods`.

## Workflow follow-up

- Archive this change after verification.
