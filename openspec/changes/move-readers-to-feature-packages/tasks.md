# Tasks

## 1. The packages

- [ ] 1.1 Move the four readers and their specs with `git mv` into the packages of design D1, and correct the packages and the imports. Verify with `./gradlew :strategies-builtin:check --no-configuration-cache`, and with `git diff -M` that only packages, imports and the name in `MapAllDirectiveReaderSpec` changed.
- [ ] 1.2 Search for the four old qualified names outside of `openspec/changes/archive`. Verify that there is no result.
- [ ] 1.3 Verify that the service file in the jar of `strategies-builtin` has as many lines as before, and that it contains the four new names.

## 2. Full verification

- [ ] 2.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 2.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
