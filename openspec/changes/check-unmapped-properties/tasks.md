# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec, matrix row or compile test first, and verify that it fails.

## 1. Ignore replaces Unset

- [x] 1.1 Add `@Ignore` with its container and its Javadoc, and remove `@Unset` (design D1). Replace the reader, and refuse both sides, no side and an empty list. Verify with unit specs of the reader for each case, and that seven readers are registered after task 2.2.
- [x] 1.2 Rename `DirectiveSink.unset` to `ignoreTarget`, and rename the values and texts that belong to it (design D2). Verify that a search for `Unset` and `unset(` finds nothing in the sources, the tests and the pages of the manual, apart from words with a different meaning.
- [x] 1.3 Correct the texts of the errors that propose `@Unset`. Verify with the existing compile tests, whose rows use the new annotation, that no result is different.
- [x] 1.4 Commit this group with `/commit-commands:commit`, signed off. Verify that `./gradlew check --no-configuration-cache` passes for it.

## 2. The levels

- [x] 2.1 Add the type for the level to the SPI, `LevelSink`, `DirectiveReader.readMapper` and `DirectiveSink.ignoreSource` with their Javadoc (design D2). Verify that a reader without `readMapper` compiles.
- [x] 2.2 Add `@Unmapped` and its reader. Verify with unit specs for each member, for `INHERIT`, for an annotation without a level, for a type and for a method.
- [x] 2.3 Add the two options as a value of its own beside `ProcessorOptions`. Verify with unit specs for each value, the upper case, an empty value and an unknown value, and with a compile test that `javac` accepts both options without a warning.
- [x] 2.4 Put the levels together in `DiscoverMappingsStage`. Verify with unit specs for each scenario of "The most exact place sets the level", also for an inherited method and for a supertype with `@Unmapped`.
- [x] 2.5 Compare the levels and the ignored sources in `SharedSignatures`, and count them in `declaresMapping`. Verify with compile tests for two supertypes with different levels, and for a method with a body that has `@Unmapped` or `@Ignore`.

## 3. The check of the target

- [ ] 3.1 Use the level in `SupplyCheck` (design D3). Verify with matrix rows for each level with a record, a constructor with setters, a bean, a builder and a nested target, and that `WARN` and `IGNORE` give the same code as `@Ignore`.
- [ ] 3.2 Verify with compile tests that a mandatory property and a `@MapAll` without an effect stay errors at each level, and that one error names only the mandatory properties at the level `WARN`.
- [ ] 3.3 Collect the warnings in `MethodTree`, and report them at the end (design D6). Rename `ReportRuleWarningsStage`. Verify with a compile test with a class that a second processor generates that each warning is reported one time, and that a mapper with an error has no warning.

## 4. The check of the source

- [ ] 4.1 Add the class for the data of a source (design D4). Verify with compile tests for a record, a class with getters, a class with public fields, a `transient` and a `static` field, an interface, an abstract class, an `Optional`, a generic class, and a class in a compiled library with private fields in a superclass.
- [ ] 4.2 Add the check (design D5). Verify with matrix rows for each scenario of "The complete sources of a method are checked" and of "A path reads a property".
- [ ] 4.3 Check the names of `@Ignore(source = …)`. Verify with compile tests for each scenario of "A wrong name in Ignore is an error", each with the level `ERROR` and `IGNORE`, and for a name without its parameter.
- [ ] 4.4 Write the message with its place. Verify with compile tests that one message names all properties, that its proposal compiles if it is copied into the mapper, and that a wrong declaration suppresses the check.
- [ ] 4.5 Verify with compile tests a method with `@MapSubtype` with and without `@Map` lines, a method that converts its complete source, a parameter that is a sequence, and a parameter that nothing reads.
- [ ] 4.6 Verify that all existing matrix rows and generated examples stay the same with the defaults.

## 5. Documentation

- [ ] 5.1 Add the page for unmapped properties with a compiled example, and put it into the navigation. Verify that it names each limit of the spec, that it has the hint for an object that a path goes through, and that the example specs and the Antora build pass.
- [ ] 5.2 Correct the pages for the construction of the target, for `@MapAll`, for builders and setters, for the compiler options, for extensions and for the migration, and the `README.md`. Verify with a search for `@Unset` and for "nothing reads" that no page contradicts the new one.

## 6. Full verification

- [ ] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
- The proposal `check-inverse-mappings` can then use the check of the source, and names `@Unset`. Correct its text.
