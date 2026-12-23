# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Write each compile test first and verify that it fails.

## 1. Proof of the null-safe mapping

- [ ] 1.1 Add a port that binds only a `NULLABLE` source (design D3), with unit specs for a nullable, a non-null and an unknown source, and for a return value with one and with two mapped parameters. Verify that the specs pass.
- [ ] 1.2 Let the child scope of a null-safe mapping use the bindings and inputs of its owner (design D2). Verify with unit specs for a binding and for a return value, and verify that the specs for container child scopes pass without a change.
- [ ] 1.3 Add the strategy for the null-safe mapping. Verify with compile tests: a conversion method, a nullable list, an `Optional` target, a binding with a `format`, a bean with declared bindings, and a method with an `@Ambient` parameter.
- [ ] 1.4 Verify with a compile test and a timeout that the expansion ends when no conversion exists. **Stop and ask if design D2 or D3 does not hold.**
- [ ] 1.5 Render a complete method body inside the mapping. Verify with a compile test for a nullable enum method with each switch style, and verify that a getter is called only one time.

## 2. Paths

- [ ] 2.1 Join the nullness of parent and member in the `Accessor` base and offer the null-safe form (design D4). Verify with unit specs, and with compile tests for a getter, an accessor method, a field and a primitive.
- [ ] 2.2 Document nullable steps on the page for nested paths, with a compiled example. Verify that the example spec passes.

## 3. No check that throws

- [ ] 3.1 Remove `requireNonNull` from `NullnessCrossing` and keep one coalesce form for a scalar (design D8). Verify with compile tests for a default with a nullable source, with a conversion before the target, with a nullable result, and with an `Optional`.
- [ ] 3.2 Let `unwrap` render `orElse(null)` as a total operation with a `NULLABLE` result (design D6). Verify with compile tests for a nullable, an unmarked and a non-null target.
- [ ] 3.3 Record a refusal for a nullable result and for a nullable source at a non-null demand (design D7). Verify with compile tests that the error names the slot, the type and the three solutions, also for a list element and for an unboxed value.
- [ ] 3.4 Verify with a search that no strategy renders `Objects.requireNonNull(` or `orElseThrow`.

## 4. No element is left out

- [ ] 4.1 Remove `iterate` from `OptionalContainer` (design D5). Verify with compile tests that `List<Optional<T>>` to `List<T>`, and a nullable result for a non-null element, are errors in a list and in a `Flux`.
- [ ] 4.2 Verify that `List<List<T>>` to `List<T>` still works, and that the integration suites of `reactor` and `reactor-blocking` pass. Update each spec that expects a dropped element.

## 5. Documentation

- [ ] 5.1 Update the fixtures and pages for nullness, optionals and collections, and `spi/README.md`. Verify that the example specs and the Antora build pass.
- [ ] 5.2 Add the migration section for 2.0.0. Verify that each replacement is a compiled example.
- [ ] 5.3 Correct the Purpose paragraphs of the main specs `default-values`, `plan-extraction` and `container-expansion` where they name a removed behaviour, because a delta cannot change them. Verify with a search for `requireNonNull`, `orElseThrow` and `drop` in `openspec/specs`.

## 6. Full verification

- [ ] 6.1 Measure the graph edges and the compile time of `TeamMapper` and `AccountMapper` before and after, with the method of `2026-12-22-guard-nullable-results`. Record the numbers in design.md. Stop and ask if one of them compiles more than 20 percent slower than before this change.
- [ ] 6.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.3 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer that names each new compile error.

## Workflow follow-up

- Archive this change before `select-by-cost-only` starts.
