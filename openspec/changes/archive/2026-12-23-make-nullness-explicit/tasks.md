# Tasks

Start only after `select-by-cost-only` is archived. Load the convention skills and `percolate-testing-conventions` before you write code. Write each compile test first and verify that it fails.

The branch `wip/make-nullness-explicit` contains reusable work: the child scope with the binding of its owner, the rendering of a complete method body in a lambda, and `NullSafeMappingSpec`. Do not use its port kind `NULLABLE_SOURCE` and its rule for one mapped input.

## 1. The null-safe mapping

- [x] 1.1 Add the relation "fits" to `Nullability` and use it in the two places of the engine (design D3). Verify with a unit spec for all nine combinations, and verify with a search that the engine contains no other comparison of nullness.
- [x] 1.2 Give the one declared source of the demand to a strategy (design D2). Verify with unit specs for a declared path, an implicit source, a constant, a target without a source, and the element of a child scope.
- [x] 1.3 Let the child scope of a null-safe mapping use the binding of its owner (design D4). Verify with unit specs for a binding and for a return value, and verify that the specs for container child scopes pass without a change.
- [x] 1.4 Do not land an operation that uses only a binding that a different operation took over (design D5). Verify with unit specs for both orders of the strategies.
- [x] 1.5 Add `NullSafeMapping` for a nullable source and for an `Optional` source (design D1). Verify with compile tests: a conversion method, a nullable list, an `Optional` target, a `format`, a bean with a path, a bean with only a constant, an `@Ambient` parameter, a method that accepts `null`, and a conversion with a nullable result.
- [x] 1.6 Verify with a compile test and a timeout that the expansion ends when no conversion exists. **Stop and ask if design D2, D4 or D5 does not hold.**
- [x] 1.7 Render a complete method body inside the mapping. Verify with a compile test for a nullable enum method with each switch style, and verify that a getter is called only one time.

## 2. Paths

- [x] 2.1 Offer a null-safe access for a nullable parent in the `Accessor` base (design D6). Verify with unit specs, and with compile tests for a getter, an accessor method, a field, a primitive, two nullable steps, a wildcard type, and a parameter that has the name of the lambda parameter.
- [x] 2.2 Document nullable steps on the page for nested paths, with a compiled example. Verify that the example spec passes.

## 3. No check that throws

- [x] 3.1 Remove `requireNonNull` from `NullnessCrossing`. Verify with compile tests for a default with a nullable source, with a conversion before and after the default, with a nullable result, and with an `Optional`.
- [x] 3.2 Let `unwrap` render `orElse(null)` as a total operation with a `NULLABLE` result, and set the weights of design D8. Verify with compile tests for a nullable, an unmarked and a non-null target, and verify that no plan of the fixtures has an ambiguity.
- [x] 3.3 Record the two refusals of design D9. Verify with compile tests for a nullable source, a nullable result, an `Optional`, an unboxed value, a return value and a path.
- [x] 3.4 Report the nearest refusal, also from a child scope, and report a self-call only as a fallback at the location of the miss (design D9). Verify with compile tests for the exact text of: a list element, a conversion that is missing, a member without a conversion next to a self-call, a self-call, and each error of `associate-by-name`.
- [x] 3.5 Report an option without an effect only for a method that has a plan. Verify with a compile test for a default that cannot be converted, and for a default next to a contradiction of a different target.
- [x] 3.6 Verify with a search that no strategy renders `Objects.requireNonNull(` or `orElseThrow`.

## 4. No element is left out

- [x] 4.1 Remove `iterate` from `OptionalContainer` (design D7). Verify with compile tests that `List<Optional<T>>` to `List<T>`, `Optional<T>` to `List<T>`, and a nullable result for a non-null element are errors in a list and in a `Flux`.
- [x] 4.2 Verify that `List<List<T>>` to `List<T>` still works, that `Optional<A>` to `Mono<B>` gives an empty `Mono`, and that the integration suites of `reactor` and `reactor-blocking` pass.
- [x] 4.3 Give one value to a `Flux` as `Mono.justOrEmpty(x).flux()` for a nullable source, and to a `Mono` as `Mono.justOrEmpty(x)` (design D7, added after the review). Verify with compile tests for a value, a conversion, and a method that accepts `null`.
- [x] 4.4 Make `Flux<Optional<T>>` to `Flux<T>`, `Optional<T>` to `Flux<T>`, and a `null` value for a `Flux<@Nullable T>` errors. Verify with compile tests, and verify that `Flux<Mono<T>>` still works.

## 5. Existing specs and documentation

- [x] 5.1 Update each spec that expects a guard that throws or a dropped element. The prototype found them in `NullableResultSpec`, `SelfCallSpec`, `DeclaredSourceSpec`, `GenericNullnessSpec`, `CompileTimeSwitchesDocExampleSpec` and the specs for the nullness, optionals and collections pages. **Stop and ask if a different integration spec fails.**
- [x] 5.2 Update the fixtures and pages for nullness, optionals and collections, and `spi/README.md`. Verify that the example specs and the Antora build pass.
- [x] 5.3 Add the migration section for 2.0.0, with the two behaviour changes for code without null marking. Verify that each replacement is a compiled example.
- [x] 5.4 Correct the Purpose paragraphs of the main specs `default-values`, `plan-extraction` and `container-expansion` where they name a removed behaviour, because a delta cannot change them. Verify with a search for `requireNonNull`, `orElseThrow` and `drop` in `openspec/specs`.

## 6. Full verification

- [x] 6.1 Repeat the measurement of design.md. Record the numbers there. Stop and ask if `TeamMapper` has more than 500 operations.
- [x] 6.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 6.3 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer that names each new compile error.

## Workflow follow-up

- Archive this change before `add-using-method` starts.
- Delete the branch `wip/make-nullness-explicit` after the archive, if the user agrees.
