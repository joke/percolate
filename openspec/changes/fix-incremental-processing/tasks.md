# Tasks

## 1. Originating element

- [x] 1.1 Add a compile test in `processor` with a `Filer` that records the originating elements. Cover one mapper, two mappers, and a debug graph. Verify that the two class cases fail before the fix.
- [x] 1.2 Add the mapper type as the originating element in `AssembleMapperType`. Verify that the test from 1.1 passes and that the generated source text does not change in the existing doc example specs.

## 2. Gradle proof

- [x] 2.1 Make a small Gradle project outside the repository that uses the built jars. Compile it, change a bean type, and compile it again with `--info`. Verify that Gradle reports an incremental compilation and that the generated class agrees with the changed bean. Record the output in design.md.

## 3. Full verification

- [x] 3.1 Run `./gradlew check --no-configuration-cache` and verify that it passes without violations. NEVER continue if there are violations.
- [x] 3.2 Commit the completed work with `/commit-commands:commit` and verify that the working tree is clean.

## Workflow follow-up

- Archive the change after the review requirements of the project are satisfied.
