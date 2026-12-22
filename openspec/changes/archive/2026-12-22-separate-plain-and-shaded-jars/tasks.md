# Tasks

## 1. Separate the jar files

- [x] 1.1 Set the classifier `plain` on the `jar` task in `lib/javapoet/build.gradle`. Run `:lib:javapoet:shadowJar` and then `:lib:javapoet:jar`. Verify that `javapoet-<version>.jar` still contains classes below `io/github/joke/percolate/lib/javapoet`.
- [x] 1.2 Set the classifier `plain` on the `jar` task in `processor/build.gradle`. Run `:processor:shadowJar` and then `:processor:jar`. Verify that `processor-<version>.jar` still contains classes below `io/github/joke/percolate/lib`.

## 2. Full verification

- [x] 2.1 Run `./gradlew jar shadowJar --no-configuration-cache` and verify that it passes.
- [x] 2.2 Run `generateMetadataFileForMavenPublication` for both modules. Verify that `module.json` lists no file with the classifier `plain`.
- [x] 2.3 Run `./gradlew check --no-configuration-cache` and verify that it passes without violations. NEVER continue if there are violations.
- [x] 2.4 Commit the completed work with `/commit-commands:commit`. Verify that the commit is signed off.

## Workflow follow-up

- Archive the change after the review requirements of the project are satisfied.
