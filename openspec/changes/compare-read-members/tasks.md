# Tasks

> Start only after `narrow-type-seam` is archived. Check the names in the design first, because that change was not complete while this plan was written.

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. The member of a read

- [x] 1.1 Give `Read` the member, `Read.of`, `Read.withoutMember` and `withResult`, and remove its constructors and `at` (design D1). Port the three built-in accessors, `SourceReads.absentable`, `FetchAccessor`, `KeyedFixtureAccessor` and the specs that make a `Read`. Verify with unit specs for the member, the position and the result of both forms, and with the specs of the accessors, that each one states the member that it found.
- [x] 1.2 Describe the member and the read without one in the section about an accessor in `extending.adoc`, and show a `Read` before and after on the migration page. Verify with the Antora build and `RoleDocExampleSpec`.

## 2. The names of a target

- [x] 2.1 Move the rule of `TargetCheck.match` to `TargetNames`, and use it in `CheckedObjects.member` (design D5). Verify with unit specs for an equal name, a different first letter, a different later letter, and two names that differ only in the first letter. Verify that `UnmappedPatchSpec` passes without a change.

## 3. The resolved path

- [x] 3.1 Add `SourcePath` and `SourcePaths` with `resolve` and `below` (design D2), and replace `SourcePathCheck.types` in `CheckedObjects`, `MappingSources` and `PropertyTypes`. Verify with unit specs for a parameter, a segment with two reads, a read without a member, and a path that does not exist, and that all compile tests of `strategies-builtin` pass without a change.

## 4. The comparison and the data

- [x] 4.1 Write compile tests with `FetchAccessor` for the first two rows of the table in the design, for `@MapAll`, and for a value that a different declaration replaces, and one for each row with `isOpen`. Verify that they fail before 4.2 and 4.3, and commit them together with these tasks.
- [x] 4.2 Compare the segments in `PathMatch` by their elements, else by their names (design D3), and use a `SourcePath` in `SourceCheck` and `CheckedObjects`. Verify with `PathMatchSpec`, `SourceCheckSpec` and `CheckedObjectsSpec`, and that no text of an error changes.
- [x] 4.3 Find the data in `SourceData` from the reads (design D4), and remove `propertyOf`, `isGetter`, `decapitalized` and `candidates`. Verify with `SourceDataSpec`, also for two names of one method, that `UnmappedSourceDataSpec` passes without a change, and that no class of `processor` contains `"get"` or `"is"` as a prefix.
- [x] 4.4 Measure the compilation of a mapper with the level `ERROR` for a source with 200 properties, before and after this group. Verify that the difference is less than one second, or keep the reads of one parent (design, Risks), and record the numbers in the design.
- [x] 4.5 Correct "Which names are properties" in `unmapped-properties.adoc`, and add the case `isOpen` with its solutions to the migration page. Verify with the Antora build.

## 5. Full verification

- [ ] 5.1 Verify with `git diff` against the start of the change that no existing expected text and no expected generated code of a compile test changed.
- [ ] 5.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 5.3 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
- `share-property-names` and `organize-spi-packages` start after this change.
