# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Write each compile test first and verify that it fails.

## 1. Read each annotation

- [x] 1.1 Rename the option to `percolate.nullness.annotations.nullable` and add `percolate.nullness.annotations.nonnull`. Verify with `ProcessorOptionsReaderSpec` and `PercolateProcessorSpec` for an absent, an empty, a single and a multiple value, and verify that the processor does not declare the old name.
- [x] 1.2 Add the annotations for "non-null" to `NullabilityAnnotations`, with `@NonNull` of JSpecify as the default. Verify with a unit spec for the default and for an additional annotation.
- [ ] 1.3 Let the resolver use the order of design D3, with the annotations of the method, field or parameter itself. Verify with unit specs for each rule, for `@NonNull T` with a `@Nullable` type argument, for contradictory annotations, for contradictory marks, and for a mark on a module.
- [ ] 1.4 Verify with compile tests that an annotation that is permitted only on methods, fields and parameters works on a getter, a field, a constructor parameter, a setter parameter, and the parameter and the result of a conversion method. Verify that it does not describe the elements of a list.
- [ ] 1.5 Update the section of `compile-time-switches.adoc` for the renamed option, and add the new option with a compiled example of an annotation that is only permitted on methods. Verify that the example spec passes.

## 2. Two states

- [ ] 2.1 Add `percolate.nullness.default` with the values `nonnull` and `nullable`. Verify with unit specs for upper and lower case, for an unknown value and for an absent option.
- [ ] 2.2 Let the resolver use this option for a position without an answer and for `@NullUnmarked` (design D1). A primitive type and `void` stay non-null. Verify with unit specs for both values.
- [ ] 2.3 Remove `UNKNOWN` and `join` from `Nullability`. Correct the unit specs that use `UNKNOWN` in `spi`, `processor`, `strategies-builtin` and `reactor`. Verify with a search for `UNKNOWN` in the Java and Groovy files. The enum constant of the shipment example is a different one.
- [ ] 2.4 Remove the special cases for an unknown nullness in the strategies and their comments. Verify that their unit specs and the integration tests pass. **Stop and ask if an integration test of the default value fails.**
- [ ] 2.5 Add compile tests for the cases of design D2 without null marking, for both values of the option. Compare the complete generated code. Add these cases: a conversion of a list, a list of `Optional` values, a `@Nullable` conversion result for a list element, and a `@NullUnmarked` class in a `@NullMarked` package.
- [ ] 2.6 Verify with a compile test that a mapper without annotations generates the same code as before this change. Use a fixture with a getter, a list, a nested list and a conversion method.
- [ ] 2.7 Correct the comment in `package-info.java` of the `mapannotation` example, because it names `UNKNOWN`. Verify that the example spec passes without a change to the generated code.
- [ ] 2.8 Rewrite "Code without null marking" in `defaults-and-nullness.adoc` with the order of the rules and a compiled example for each value of the option. Name the limits of `nullable` for a `Flux` and for `T` to `List<T>`. Add the option to `compile-time-switches.adoc`, and correct the section about nullness in `extending.adoc`. Verify that the example specs pass.
- [ ] 2.9 Replace the warning about code without null marking on the migration page. List the mappings that are a compile error now, the renamed option, and the removed constant for authors of strategies. Verify that each replacement is a compiled example.

## 3. Find hidden annotations

- [ ] 3.1 Add the probe to the `annotations` module (design D4), and a component that asks it one time for each compilation. Verify with a unit spec for a visible and for a missing annotation.
- [ ] 3.2 Add the search in a class file (design D5). Verify with unit specs for a class with the annotation, a class without it, a nested class, a class in a named module, a missing class file, a class of the JDK, and an annotation that is not permitted on types. **Stop and ask if the lookup needs a different rule than design D5.**
- [ ] 3.3 Let `ExpandStage` record the classes that the resolver reads, and put their names into the `MapperContext` (design D6). Verify with a unit spec that the graph and the strategies do not get a new type or method.
- [ ] 3.4 Let `MapperStep` check the recorded classes at the end of a round, and pass the root types of the round to it from `PercolateProcessor`. Verify with unit specs for a class from source, a class from a previous round, a nested class from source, a compiled class, and a deferred mapper.

## 4. Report hidden annotations

- [ ] 4.1 Add `percolate.nullness.unreadable` with the values `error` and `ignore`. Verify with unit specs for upper and lower case, for an unknown value and for an absent option.
- [ ] 4.2 Report the error of design D7 for each class and mapper. Verify with a unit spec for the text with a compiler of version 11, 17, 21 and 25.
- [ ] 4.3 Add compile tests with compiled classes. Put a probe without its annotation first on the class path, because the build uses a JDK that hides nothing. Test each scenario of "Hidden annotations are an error" in `nullability` that does not need a second JDK.
- [ ] 4.4 Verify on JDK 17 and JDK 21 with the built jars in a temporary project outside the repository: an error without the compiler argument, no error with it, an error for an unchanged class in an incremental Gradle build, and an error for a class on the module path. Record the versions and the results in design.md.
- [ ] 4.5 Verify with a simulated compiler of version 11 that the error does not name the compiler argument.
- [ ] 4.6 Record how many compiled classes the documentation mappers read, and how many of them are not in the selected plan. Write the numbers into design.md. **Stop and ask if a class that the plan does not use can cause an error in a documentation mapper.**
- [ ] 4.7 Document hidden annotations and the option in the manual, with the compiler argument for Gradle and for Maven, and add them to the migration page. Verify that the Antora build passes.

## 5. Full verification

- [ ] 5.1 Correct the Purpose paragraph of the main spec `nullability`, which names `UNKNOWN`, because a delta cannot change it. Verify with a search for `UNKNOWN` and `percolate.nullable.annotations` in `openspec/specs`, `docs` and `*/src/docs`.
- [ ] 5.2 Verify with the scenarios of each delta that a test exists for each of them, and list the tests in the pull request.
- [ ] 5.3 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 5.4 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer that names the removed constant, the renamed option and each new compile error.

## Workflow follow-up

- Archive this change before `element-nullness` starts.
