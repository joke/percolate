# Design

## Context

Both modules set an empty classifier on `shadowJar`, because the shaded jar is the main artifact. `apiElements` and `runtimeElements` publish only `shadowJar`. The `jar` task still exists and uses the same default file name.

These results come from a scratch clone:

| Command | Result before the fix |
|---|---|
| `:processor:jar` | Success. The jar shrinks from 5.8 MB to 316 KB and has 0 relocated classes |
| `:lib:javapoet:jar` | Success. The jar shrinks from 110 KB to 11 KB and has 0 relocated classes |
| `jar shadowJar` | Failure. `:spi:compileJava` uses the output of `:lib:javapoet:jar` without a declared dependency |

`check` and `assemble` do not run the `jar` task of these modules, so they are not affected.

```mermaid
flowchart LR
  subgraph before
    J1[jar] --> F1[processor-V.jar]
    S1[shadowJar] --> F1
  end
  subgraph after
    J2[jar] --> P2[processor-V-plain.jar]
    S2[shadowJar] --> F2[processor-V.jar]
  end
```

## Goals / Non-Goals

**Goals:**
- Each task writes to its own file.

**Non-Goals:**
- No change to the published artifacts or to the relocation rules.

## Decisions

### D1: Give the plain jar the classifier `plain`

Set `archiveClassifier` to `plain` on the `jar` task in each of the two `build.gradle` files. The setting is a fact of the module. Thus it stays out of the conventions plugin.

A test in a scratch clone showed that `jar shadowJar` passes, that both files exist, and that the generated Gradle metadata lists only the shaded jar.

Alternatives:
- Disable the `jar` task. Rejected: we did not test it, and a disabled task still declares the shared file as its output.
- Give the shaded jar a classifier. Rejected: this changes the published coordinates.

## Risks / Trade-offs

- [A script uses the plain jar by its old name] → The repository contains no such script. The old name now always gives the shaded jar.
