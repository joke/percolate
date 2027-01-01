# Tasks

Each group ends with a signed-off commit. Before it, `./gradlew :strategies-builtin:check --no-configuration-cache` passes.

## 1. The rule

- [ ] 1.1 Change the feature "a method of a builder that only a method with is would name is no property" in `GetterNameSpec`: percolate now reports that nothing sets `open`. Add a feature with `@MapAll` and a source with `isOpen` and `open`: the generated code sets both. Verify that both fail before 1.2, and commit them together with it.
- [ ] 1.2 Add the name without `is` to `known` in `ExtraMethods` (design D1). Verify with `ExtraMethodsSpec`: the row with the builder methods `isOpen` and `open` now has no extra, a row with a third method `add` has only `add` as an extra, and the row "the name without is does not cover such a method" does not change.
- [ ] 1.3 Correct the comment of `ExtraMethods` and the list in "Methods of a builder that are no property" in `target-construction.adoc`: `isTag()` counts with each result. Verify with the Antora build in the main directory or in a clone.

## 2. A generic Lombok class

- [ ] 2.1 Add a feature to `SameModuleLombokSpec` that maps `Box<A>` to `Box<C>` with a method from `A` to `C`. `Box<T>` has a real `@lombok.Value @lombok.Builder`. Verify that the generated code contains `Box.<C>builder()`, with Lombok first and with percolate first.

## 3. Full verification

- [ ] 3.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 3.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
