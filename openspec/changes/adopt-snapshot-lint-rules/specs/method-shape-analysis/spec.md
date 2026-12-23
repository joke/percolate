# Spec Delta

## REMOVED Requirements

### Requirement: The ruleset is consumed as a versioned artifact, composed locally

**Reason**: It required a released `io.github.joke.pmd:rules` artifact and forbade snapshots. Percolate now
uses the `io.github.joke.lint` rules, which have no release yet.

**Migration**: The two requirements added below replace it. A timestamped snapshot is a valid pin. A floating
`-SNAPSHOT` version is still forbidden.

## ADDED Requirements

### Requirement: The ruleset is a published artifact pinned to one build

The PMD ruleset SHALL be consumed as the published artifact `io.github.joke.lint:pmd-rules` on the `pmd`
configuration, referenced by its classpath resource name. It SHALL be pinned to one build, a release or a
timestamped snapshot, and never to a floating `-SNAPSHOT` version, which would let the rules change without
a commit.

#### Scenario: The ruleset artifact is pinned to one build

- **WHEN** `percolate.conventions.gradle` is inspected
- **THEN** the `pmd` configuration declares `io.github.joke.lint:pmd-rules` at a released version or a
  timestamped snapshot version, and no version ends in `-SNAPSHOT`

#### Scenario: Configuration stays central

- **WHEN** any module's `build.gradle` is inspected
- **THEN** it configures no PMD setting of its own, and names no rule — the conventions plugin holds the
  whole configuration

### Requirement: Local ruleset composition lives in one file or none

Gradle's `ruleSets` cannot subtract from a referenced ruleset, so any percolate-local exclusion or property
override SHALL live in a single local ruleset file that references the published one. That file SHALL NOT
reimplement a rule's logic. If no local composition is required, the file SHALL NOT exist.

#### Scenario: No local composition, no local file

- **WHEN** the PMD configuration is inspected and percolate requires no exclusion or property override
- **THEN** `ruleSets` names the published ruleset resource directly and no local ruleset file exists
