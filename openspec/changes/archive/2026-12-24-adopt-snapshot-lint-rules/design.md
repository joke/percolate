# Design

## Outcome

`lint-rules` 1.0.0 was released on 2026-12-24, before this change was archived. The build pins `pmd-rules` and
`codenarc-rules` 1.0.0 from Maven Central, and the snapshot repository is removed. The snapshot decisions and
the snapshot risks below no longer apply.

## Context

`percolate.conventions.gradle` applies PMD and CodeNarc to every Java and Groovy module. The current wiring:

- PMD: `pmd 'io.github.joke.pmd:rules:0.1.0'`, `ruleSets = ['rulesets/java/joke-strict.xml']`, `pmd-dist` 7.26.0.
- CodeNarc: `.codenarc.groovy` at the repository root, CodeNarc `3.7.0-groovy-4.0`, zero-violation gate on priorities 1 to 3.

The reference project (spock-deepmock) uses the snapshot artifacts `io.github.joke.lint:pmd-rules` and `io.github.joke.lint:codenarc-rules`, published only to the Sonatype snapshot repository. Its PMD ruleset is referenced through `config/pmd/library.xml`. That file exists to exclude rules that conflict with the library. Percolate does not use it.

## Goals / Non-Goals

**Goals**

- Use the same snapshot rule versions as spock-deepmock.
- Keep the ruleset selection unchanged for PMD: `rulesets/java/joke-strict.xml`, with no excludes.
- Use the same CodeNarc ruleset that spock-deepmock uses: `rulesets/groovy/joke-strict.groovy`.
- Make every violation a real fix in source or test code.

**Non-Goals**

- No repo-local ruleset file (`config/pmd/library.xml` or similar).
- No `<exclude>` entries and no suppression annotations added to satisfy the rules.
- No change to Java 11, `-Werror`, Error Prone, NullAway, Spotless, or pitest configuration.

## Decisions

### Snapshot repository scoped to the lint group

Add the snapshot repository exactly as spock-deepmock does, with `snapshotsOnly()` and `includeGroup 'io.github.joke.lint'`. Every other dependency keeps resolving from Maven Central.

Alternative considered: a plain `mavenLocal()` or a Maven Central version. Rejected because the requested rule artifacts exist only as snapshots.

### Versions pinned to spock-deepmock

- `io.github.joke.lint:pmd-rules:1.0.0-20261215.141713-18`
- `io.github.joke.lint:codenarc-rules:1.0.0-20261215.141713-18` (latest snapshot; the reference's older build `20261009.181420-3` is superseded)
- `org.codenarc:CodeNarc:4.0.0`

PMD dist stays at 7.26.0, as in both projects. Timestamped snapshot versions pin the exact rule build, but only for as long as the snapshot repository keeps it (see Risks).

Build `20261216.140112-19` of both artifacts appeared after these versions were chosen. spock-deepmock still pins build 18 (checked 2026-12-24), so percolate stays on build 18.

### A timestamped snapshot is an accepted pin

The `method-shape-analysis` spec required a released ruleset artifact and forbade snapshots. Its reason is that the rules must not change without a commit. A timestamped snapshot version keeps that property, because it names one build. The requirement now permits a release or a timestamped snapshot, and still forbids a floating `-SNAPSHOT` version.

Alternative considered: wait for `lint-rules` 1.0.0. Rejected because this change exists to adopt the snapshot rules now.

### CodeNarc configuration is inline in the conventions plugin

Replace the `.codenarc.groovy` file reference with the inline `config = resources.text.fromString(...)` block that loads `rulesets/groovy/joke-strict.groovy`. Keep the zero-violation gate on priorities 1 to 3. Delete `.codenarc.groovy`, since no module reads it after this change.

Alternative considered: keep `.codenarc.groovy` and point it at the snapshot ruleset. Rejected because the requested setup is the reference's inline form, and a second configuration file would remain.

### No excludes

The reference's exclusions are constraints of the spock-deepmock library. Percolate does not share them. Any violation they would have covered is fixed in code. If a rule proves wrong for percolate, the change stops and the rule is raised with the user. No exclude is added.

## Risks / Trade-offs

- **Snapshot paths are unverified.** The ruleset paths `rulesets/java/joke-strict.xml` and `rulesets/groovy/joke-strict.groovy` are taken from the reference. The first resolution of the artifacts must confirm them. If a path differs, the change stops and the mismatch is reported.
- **Large violation count.** Earlier work recorded about 2,600 CodeNarc violations under the lint rules. The refactor is expected to be large. Work proceeds one rule and one module at a time, with a commit per rule and module, so each step can be reverted on its own.
- **Snapshot drift.** Snapshot artifacts can change without notice. The timestamped versions above pin the exact build, so a change in the rules needs a deliberate version bump.
- **Snapshot expiry.** Central Portal removes snapshots after a period, [currently documented as 90 days](https://central.sonatype.org/publish/publish-portal-snapshots/). Build 18 was published on 2026-12-15, so from about mid-March 2027 a build without a warm cache can fail to resolve the lint rules. This also applies to rebuilding a release tag. Neither artifact has a release on Maven Central yet (checked 2026-12-24). The fix is to pin `lint-rules` 1.0.0 when it is released.
- **Build time.** Extra resolution from the snapshot repository and stricter checks lengthen `check`.

## Baseline

Findings when the rules were wired in (`42bfe6f0`, CodeNarc build 18), taken from the task notes of that run:

| Module             | PMD | CodeNarc (priority 2) |
| ------------------ | --- | --------------------- |
| annotations        | 0   | 3                     |
| spi                | 0   | 421                   |
| processor          | 0   | 647                   |
| strategies-builtin | 0   | 1529                  |
| reactor            | 0   | 48                    |
| reactor-blocking   | 0   | 33                    |
| **Total**          | 0   | 2681                  |

Forced run of `./gradlew check --no-configuration-cache --continue --rerun-tasks` on 2026-12-24 (`19204c6d`): zero PMD and zero CodeNarc findings in every module, all 175 tasks executed, pitest thresholds met. A temporary violating file for each tool made `pmdMain` and `codenarcTest` fail, so both rule sets are loaded.
