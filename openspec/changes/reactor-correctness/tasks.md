# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. The earlier changes of the branch replace most of the engine. Before you start, compare this plan with the code, and correct it where a name or a rule is different.

## 1. The matrix first

- [x] 1.1 Add rows for two subscriptions to a `Flux` from a `List`, a `Set` and an array, with and without a conversion. Add rows for an empty `Mono` and a blocking target: a value, a list, an array, an element and the argument of a method. Verify that the present outcomes are recorded.
- [x] 1.2 Add a compile test for each module with a processor path without reactor-core. Verify that it fails with the present code.

## 2. The corrections

- [x] 2.1 Replace the class literals (design D1). Verify with the test of 1.2, and with a search for `Flux.class` and `Mono.class` in the production code.
- [x] 2.2 Open collections and arrays as in design D2. Verify with the rows for two subscriptions.
- [x] 2.3 Declare how a `Mono` gives its value (design D3). Verify with the rows for an empty `Mono`.
- [ ] 2.4 Verify that no row of the matrices of both modules states a present outcome.

## 3. Documentation

- [ ] 3.1 Correct the pages for reactive containers and the migration page. Verify with the example specs and the Antora build.

## 4. Full verification

- [ ] 4.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 4.2 Commit with `/commit-commands:commit`, signed off, as `fix!` with a `BREAKING CHANGE` footer.
