# Design

## Context

See proposal.md for the motivation. These facts control the design:

- `SourceCandidates.matchingSource` has two sources for a port: the pinned source of the binding, or, at a return root without a binding, the first input of the scope with a matching type and nullness.
- A scope declares its inputs with a name and a visibility. An `@Ambient` parameter is `INHERITED`; each other parameter and each container element is `LOCAL`. Thus the engine can apply the rule without knowledge of `@Ambient`.
- A binding of the return value works today with `@Map(target = "", source = "…")`, also together with bindings for children. It is not documented, and no spec covers it.
- The current behavior for ambient parameters is not an accident. The spec `ambient-parameters` requires it. This change reverses that decision.

A prototype of D1 passed all integration tests and compiled all example mappers without a change. One unit spec failed, because it asserts that the first of two parameters wins. The prototype did not contain D2, D3 and D4.

## Goals / Non-Goals

**Goals:**
- Each demand has at most one source, and this source is known before the expansion of the demand.

**Non-Goals:**
- An implicit mapping of bean properties with equal names.
- A rule for the arguments of a conversion method. The argument is the value that needs the conversion.
- A change of the nullness rules (`make-nullness-explicit`).

## Decisions

### D1: The implicit source is the only `LOCAL` input

**This changes a rule of the engine**: an input is no longer selected by its type.

```mermaid
flowchart TD
  D[demand] --> P{declared source path?}
  P -- yes --> N[the named source]
  P -- no --> R{return value or element?}
  R -- no --> X[no source]
  R -- yes --> K{bound by a directive,<br/>for example a constant?}
  K -- yes --> X
  K -- no --> O{exactly one LOCAL input?}
  O -- yes --> I[the implicit source]
  O -- no --> X
  N --> F{type fits the port?}
  I --> F
  F -- yes --> B[bind]
  F -- no --> M[miss: a conversion can produce the value]
```

The count uses the visibility only. It is the same rule for a method scope and an element scope, because an element scope has exactly one `LOCAL` input. The type is examined after the source is known.

A directive that binds the return value without a source, for example a `constant`, removes the implicit source. Without this rule, a direct assignment of the parameter wins, and the constant has no effect. This is an error on `main` today: `@Map(target = "", constant = "x") String text(String s)` does not compile.

The implicit source stays lazy: the engine materialises it when a port fits. An unused parameter does not enter the graph.

Alternatives:
- *Each method must name its source.* Rejected: with one parameter there is no other possibility. In the prototype, 5 of 31 example files needed an additional annotation without a gain. MapStruct uses the same rule for lists and enums.
- *An error for `String text(String something)`.* Rejected: it needs a special rule for equal types. The author asked for this method. Other mappings do not call it, because a direct assignment costs less.
- *Two matching parameters are an ambiguity of the cost.* Rejected: the association must not depend on the cost.

### D2: `target` gets an empty default

`Map.target()` gets the default `""`. The reader uses an empty target path if the member is not written. The position of an error is the annotation in this case, because there is no written value.

The rule about presence does not change: `source`, `constant` and the options are still present only if the author wrote them. Alternative: a new annotation for the return value. Rejected: it needs the same members as `@Map`.

### D3: The expansion records a missing source

If a demand at the return location of a method has no binding, no declared children and no implicit source, the expansion records a refusal on the demanded value. The existing renderer reports the refusals of the deepest miss. A conversion creates intermediate values at the same location, so each of them must carry the refusal; otherwise the error for a list names a `Stream`.

The refusal has an effect only if no plan exists. Thus a constant return value stays valid.

Alternative: a validation stage before the expansion. Rejected: this stage must know which strategies need no source.

### D4: The self-call error uses the source of the demand

`SelfCallConstraint` puts the types of all parameters in its message, also those of ambient parameters. It will name only the source of the return value. It will first name the missing conversion from the source type to the return type, and then the conversion of a part, such as the element type.

### D5: The error for an intermediate uses the refusal of its demand

A list without a conversion of its elements stops at the intermediate `Stream<B>`, but the self-call refusal is on the demand `List<B>`. The renderer reported only refusals of the deepest miss, so the author saw the generic text. It now uses the refusals of the nearest demand above the miss at the same location. An intermediate always has the location of its demand, so a refusal of the return value never hides a missing member. This changes `realisation-validation` and `strategy-refusals`.

### Positions of the errors

- The error for a missing source is transient, because a later round can add a producer. A deferred error keeps only its text and is positioned at the mapper type (`processor`, "MapperStep"). Thus the text names the method.
- The duplicate error carries the second annotation. `javac` shows it at the method, because it does not find the position of a repeated annotation. This is the same for each duplicate target on `main`.

## Risks / Trade-offs

- [A mapper of a user has two parameters and depends on the first match] → This is a compile error that names the solution. The generated code can never change to a different source without an error, with one exception: a method with one mapped parameter that returned an ambient value now converts the mapped parameter. This is the correction.
- [The unfinished work for `make-nullness-explicit` counts the `LOCAL` inputs in its own port kind] → It is on the branch `wip/make-nullness-explicit`. Its redesign uses the rule of this change.

## Migration Plan

The release notes and the commit footer name both breaking changes. The solution is one line: `@Map(source = "…")` at the method. No option restores the old behavior.
