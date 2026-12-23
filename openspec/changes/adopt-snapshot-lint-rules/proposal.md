# Proposal

## Why

The repository runs PMD and CodeNarc with rule sets that are pinned to older released artifacts. The spock-deepmock project already uses the newer snapshot rule artifacts from `io.github.joke.lint`. Percolate must adopt the same rule versions before its final release, so both projects are checked against one rule set.

## What Changes

- PMD uses the snapshot artifact `io.github.joke.lint:pmd-rules` instead of `io.github.joke.pmd:rules:0.1.0`. The ruleset stays `rulesets/java/joke-strict.xml`, with no excludes.
- CodeNarc uses the snapshot artifact `io.github.joke.lint:codenarc-rules` and CodeNarc 4.0.0, with the `rulesets/groovy/joke-strict.groovy` ruleset.
- The `.codenarc.groovy` project ruleset is removed. Its role is taken over by the shared ruleset.
- The snapshot repository is added. Its content filter limits it to the `io.github.joke.lint` group.
- Source code and tests are refactored wherever the new rules report violations. Rules are not suppressed or excluded.
- **BREAKING** for the build: code that passed the old rule sets may fail the new ones. Every fix is a real code change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `method-shape-analysis`: the PMD ruleset comes from `io.github.joke.lint:pmd-rules`. The pin can be a release or a timestamped snapshot. It was a release of `io.github.joke.pmd:rules` only. The method-shape rules themselves do not change.

## Impact

- `buildSrc/src/main/groovy/percolate.conventions.gradle`: PMD and CodeNarc dependencies, CodeNarc configuration, and the snapshot repository.
- `.codenarc.groovy`: removed.
- Production and test Java and Groovy sources in every module: refactored to satisfy the new rules.
- Build time: `check` may take longer because the snapshot artifacts are resolved from a separate repository.
