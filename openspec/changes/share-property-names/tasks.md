# Tasks

> Start only after `compare-read-members` is archived.

Each group ends with a signed-off commit. Before it, `./gradlew :strategies-builtin:check --no-configuration-cache` passes.

## 1. The class for names

- [x] 1.1 Add rows to `GetterPathResolverSpec` and `MethodPathResolverSpec` for the table of design D2 and for a method `issue()`. Verify that they pass with no change to the production code.
- [x] 1.2 Add `PropertyNames` with `property`, `getterProperty`, `isBoolean` and `method` (design D1). Verify with `PropertyNamesSpec`: an empty prefix, two capital letters after the prefix, a name that is only the prefix, a small letter after the prefix, an empty property, and `is` with a `boolean`, a `Boolean` and a `String` result.

## 2. The users that do not change behaviour

- [x] 2.1 Use `PropertyNames` in `Setters` and `BuilderAssembly.prefixed`, and remove `property`, `isAccessorName` and `decapitalize` from `Setters`. Verify with the unit specs of the package `assembly`.
- [x] 2.2 Use `PropertyNames` in `GetterPathResolver`, and remove `hasPrefix`, `decapitalize`, `capitalize` and `isBooleanReturn`. Verify with `GetterPathResolverSpec`, with the rows of 1.1 unchanged.

## 3. One rule for a getter

- [x] 3.1 Write compile tests for the scenarios of the spec "A getter is named by its prefix and its result". Verify that they fail where the behaviour is new before 3.2 and 3.3, and commit them together with these tasks.
- [x] 3.2 Use `getterProperty` in `MethodPathResolver`, and remove the pattern (design D3). Verify with `MethodPathResolverSpec` for a `String isOpen()` and a `boolean isActive()`, with the rows of 1.1 unchanged.
- [x] 3.3 Use `getterProperty` in `ExtraMethods`, and remove `propertyOf(Member)` if it then has no content. Verify with `ExtraMethodsSpec` for a `String isOpen()`.
- [x] 3.4 Leave out static methods in `GetterPathResolver.segment` (design D4). Verify with `GetterPathResolverSpec`, and with compile tests for the two scenarios with a static getter that fail before this task.
- [ ] 3.5 Add the case to the migration page, at the case `isOpen` of `compare-read-members`, and check "Which names are properties" in `unmapped-properties.adoc`. Verify with the Antora build.
- [ ] 3.6 Verify with a search that in the main sources of `strategies-builtin` only `PropertyNames` calls `isUpperCase`, `toLowerCase` or `toUpperCase` of `Character`, and that no class has a pattern for a getter.

## 4. Full verification

- [ ] 4.1 Verify with `git diff` against the start of the change that no existing expected text and no expected generated code of a compile test changed, except for a list of properties that now has a method with `is`, or no longer has a static getter.
- [ ] 4.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 4.3 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
