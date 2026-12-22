# Design

## Context

`SourceCandidates.matchingSource` looks for a source in three steps: the pinned source of the binding, then any source value that is already in the graph, then a method parameter. When the type of the pinned source does not match, the search continues. It then finds a value that a different binding needs. That value has the correct type and no cost, so it wins over the conversion.

These cases are incorrect today. Each was tested with the current code:

| Mapper | Generated today |
|---|---|
| `a` from `s.name`, `b` from `s.x` with `String conv(A)` | `b` gets `name` |
| `a` from `Long count`, `b` from `int big` | `b` gets `count` |
| `a` from `List<String> one`, `b` from `List<A> two` | `b` gets `one` |
| `b` from an `Optional` with a default, `a` from a nullable `String` | `b` gets the value of `a` |
| `kids`, `one` and `opt` of a tree node | all three get `one` |
| `a` from `s.in`, nested target `b.v` | `b` gets `in`, and `b.v` is ignored |
| `map(String raw, S s)`, `b` from `s.x` | `b` gets `raw` |
| `b` with a `constant`, `a` of the same type | compile error: the constant has no effect |

```mermaid
flowchart TD
  D[demand for a source] --> P{binding declares a source?}
  P -- yes --> S[use only this source]
  P -- no --> R{return value or element?}
  R -- yes --> I[use the parameters or the element]
  R -- no --> N[use no source]
  S --> M[type does not match: convert]
```

## Goals / Non-Goals

**Goals:**
- The binding alone selects the source of a target.

**Non-Goals:**
- Two parameters of the same type without a binding. The declaration order still decides.
- `@Ambient` parameters. They bind by name, and this change does not touch them.
- The source types for grounding. They still include all sources. A plan over an incorrect source is not reachable.

## Decisions

### D1: The location and the binding of the demand select the source

A `BY_TYPE` port gets one of three supplies:

1. The demand has a pinned source: only this source.
2. The demand has no pinned source and is at the root target path: the declared inputs of the scope.
3. In all other cases: no source.

The rule uses only the target path. It does not test the kind of the scope, as `graph-expansion` requires. An element demand is also at a root path, so case 2 covers it.

This is not a shift in the architecture. "No silent sourcing" already requires declared supply, and the strategies do not change.

A prototype in a scratch clone gave correct code for all cases in the table. All integration suites passed. Only unit specs of the changed classes need new expectations. Pitest and the lint checks did not run.

Alternative: give the source of a different binding a higher cost. Rejected: an incorrect source is not an expensive source. It must not be a candidate.

### D2: Remove the search for existing source values

After D1, no demand needs the search over all source values in the graph. Remove `existingMatch` and the ranking by value id. The value index already shares a source that two bindings declare.

## Risks / Trade-offs

- [A mapper that compiles today fails] → It compiled with an incorrect value. The error names the target without a producer. State this in the release notes.
- [An intermediate value at a target location could need a parameter] → All integration suites and examples pass without it.
