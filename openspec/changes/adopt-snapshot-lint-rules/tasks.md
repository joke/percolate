# Tasks

## 1. Wire the snapshot rule artifacts

- [x] 1.1 Add the `io.github.joke.lint` snapshot repository to `percolate.conventions.gradle`, filtered with `snapshotsOnly()` and `includeGroup 'io.github.joke.lint'`, and verify `./gradlew help --no-configuration-cache` resolves without error. (Verified: configuration succeeds.)
- [x] 1.2 Replace `io.github.joke.pmd:rules:0.1.0` with `io.github.joke.lint:pmd-rules:1.0.0-20261215.141713-18` and keep `ruleSets = ['rulesets/java/joke-strict.xml']` unchanged; verify `./gradlew pmdMain --no-configuration-cache` loads the ruleset with no missing-file error. (Verified on `:spi:pmdMain`: ran and passed with the snapshot artifact.)
- [x] 1.3 Replace the CodeNarc configuration with the inline `ruleset { ruleset('rulesets/groovy/joke-strict.groovy') }` block, set CodeNarc to `4.0.0`, add `io.github.joke.lint:codenarc-rules:1.0.0-20261215.141713-18` (latest snapshot), and verify `./gradlew codenarcMain --no-configuration-cache` loads the ruleset with no missing-file error. (Verified on `:spi:codenarcTest` with build 18, `--refresh-dependencies`: ruleset loads with zero "No string found" warnings, 27 Groovy files parse, 421 priority-2 violations reported in `spi`. The earlier build 3 run gave 373 and the warnings; the baseline changes with the newer rules.)
- [x] 1.4 Confirm both ruleset paths exist inside the resolved artifacts. If either path is missing, stop and report the mismatch before continuing. (Confirmed: both paths load in Gradle runs.)
- [x] 1.5 Delete `.codenarc.groovy` and verify no file in the repository still references it (`grep -r codenarc.groovy` returns nothing outside `openspec/`). (Verified: file removed with `git rm`, no references remain.)

## 2. Baseline the violations

- [x] 2.1 Run `./gradlew check --no-configuration-cache --continue` and record PMD and CodeNarc violation counts per module in the change's `design.md` under a "Baseline" heading.
- [x] 2.2 Group the modules that report violations into one task per module, in dependency order, and add them to this file as sections 3 and onward.

## 3. Fix violations one module at a time

Sections 3 and onward are created from the baseline in task 2.2. Each module section follows the same rule:

- Fix every reported violation in production and test code. Do not add excludes, suppressions, or ruleset changes.
- If a rule appears wrong for percolate, stop and report it to the user instead of tuning it.
- Commit per rule and module, using conventional commits.
- Verify with `./gradlew :<module>:pmdMain :<module>:pmdTest :<module>:codenarcMain :<module>:codenarcTest --no-configuration-cache` passing with zero violations.

The modules below are those with findings in the `design.md` baseline, in dependency order. All were verified by the forced full `check` on 2026-12-24, which runs those four tasks for every module.

- [x] 3.1 annotations: fix 3 CodeNarc findings.
- [x] 3.2 spi: fix 421 CodeNarc findings.
- [x] 3.3 processor: fix 647 CodeNarc findings.
- [x] 3.4 strategies-builtin: fix 1529 CodeNarc findings.
- [x] 3.5 reactor: fix 48 CodeNarc findings.
- [x] 3.6 reactor-blocking: fix 33 CodeNarc findings.

## 4. Full verification

- [x] 4.1 Run `./gradlew check --no-configuration-cache` on the whole project and verify it passes with no PMD or CodeNarc violations. (Verified 2026-12-24 with `--continue --rerun-tasks`: 175 tasks executed, zero findings. Only OpenSpec files changed after that run.)
- [x] 4.2 Verify no `io.github.joke.pmd` or `.codenarc.groovy` reference remains in the repository. (Verified: the delta spec is synced into `openspec/specs/method-shape-analysis`, and `git grep` finds no reference outside `openspec/changes/`.)

## Workflow follow-up

- Archive the change after the project's review requirements are satisfied. The delta spec is already synced, so use `openspec archive adopt-snapshot-lint-rules --skip-specs`.
- Pin `lint-rules` 1.0.0 when it is released, before Central Portal removes the pinned snapshots (see the risk in `design.md`).

## Progress notes

- The wiring is in `42bfe6f0`. The code and spec fixes followed, up to `a8e91b26`.
- One production change was needed: `PercolateProcessor` takes its component factory through a package-private constructor.
