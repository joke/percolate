# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. The earlier changes of the branch replace most of the engine. Before you start, compare this plan with the code, and correct it where a name or a rule is different. For each task: first add the row or the compile test, and verify that it fails. If it passes already, keep the test and go to the next task.

## 1. Values and code

- [x] 1.1 Convert `java.sql.Date`, `java.sql.Time` and `java.sql.Timestamp` (design D2). Verify with rows that run, and with a compile test on a module path without `java.sql`.
- [x] 1.2 Generate correct code for an array as an element (design D6). Verify with rows for `List<String[]>`, `Set<String[]>[]` and `List<Optional<String>[]>`, compiled with `-Xlint:all -Werror`.
- [x] 1.3 Put a complete body below the root into a helper method (design D1). Verify with rows for an enum as a property, an element, the content of an `Optional`, a nullable value and the argument of a method, with both values of `switch.style`.

## 2. Mappers

- [x] 2.1 Accept one method that two super-interfaces declare. Verify with a compile test for equal and for different return types.
- [x] 2.2 Refuse generic methods, `void` methods and generic mappers with a reason. Verify with one compile test for each.
- [x] 2.3 Name the class of a nested mapper after its outer classes (design D3). Verify with two mappers `O1.In` and `O2.In`, also as used types.

## 3. Declarations and options

- [x] 3.1 Let a source path use the name of an `@Ambient` parameter, and its key for the conversion methods. Verify with compile tests for a parameter with and without a key.
- [x] 3.2 Check `format` and `zone` in the processor. Verify with compile tests for an invalid pattern, an unknown zone, the option `percolate.time.zone`, and a valid value.
- [x] 3.3 Refuse unknown values of options (design D5). Verify with one compile test for each option with a fixed list of values.
- [x] 3.4 Report a value other than `true` or `false` for an option with these two values. Verify with one compile test.
- [x] 3.5 Let a strategy declare its options. Verify with a strategy in the test sources and `-Xlint:processing -Werror`.

## 4. Robustness

- [x] 4.1 Report an exception of a strategy with the name of its class. Verify with strategies that throw in a question and in their code.
- [x] 4.2 Load the processor on JDK 11 (design D4). Verify with a run on a real JDK 11 (a downloaded archive in the scratchpad), and check the class file version of each artifact and of its dependencies on the processor path.

## 5a. Defects that the verification of the earlier changes found

- [x] 7.1 Apply `defaultValue` to an empty presence target (design D7, defect A1). Verify with rows for `Optional` and `Mono` targets, and with a compile test for a presence type of a third party.
- [ ] 7.2 Give the static type of a container copy where the compiler expects none (design D8, defect A2). Verify with rows for nested lists and sets.
- [x] 7.3 Keep `Optional` content in a `Mono` that takes the value of a third-party presence type (defect A3). Verify with a compile test.
- [ ] 7.4 Refuse a call of a method with a checked exception where the generated code does not compile (design D9, defect A4). Verify with compile tests at the return value, at a property and in a lambda.
- [ ] 7.5 Name a private or static method that would be the only conversion (design D10, defect A5). Verify with compile tests.
- [ ] 7.6 Add `reactor` and `reactor-blocking` to `percolate-smoke` (defect A6).
- [ ] 7.7 Correct the scenario of `plan-extraction` that uses a blocking `Mono<T>` to `T` (delta spec, defect A7).

## 5. Documentation

- [ ] 5.1 Correct the pages for dates, enums, ambient parameters, options and strategies, and add the migration rows. Verify with the example specs and the Antora build.

## 6. Full verification

- [ ] 6.1 Verify that no row of a behaviour matrix states a present outcome.
- [ ] 6.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.3 Commit with `/commit-commands:commit`, signed off, as `fix!` with a `BREAKING CHANGE` footer.
