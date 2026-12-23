# Design

## Context

See proposal.md for the motivation. Four places decide outside the cost today:

1. `CallableMethodFilter.applyPrecedence` drops a used method with the signature of an earlier method.
2. `SpecDeduplicator` does not include the call target. Two methods with one name on different receivers become one operation.
3. `NullnessCrossing` has `priority() = -1`, so the default wins over a plain assignment with the same weight.
4. `ExtractedPlan` resolves an equal cost with `Operation.getSeq()`, which is the creation order.

`SourceCandidates` is a fifth place: it takes the first parameter with a matching type.

A count over 23 compiled example mappers gave 178 values with one cheapest producer, 23 values with the same operation landed two times, and 3 real ties: a default against an assignment, an `Optional` stream against a mapped stream, and two equal conversion methods. The Reactor modules were not in this count.

## Goals / Non-Goals

**Goals:**
- One place that selects: the comparison of `Cost`.
- No silent choice.

**Non-Goals:**
- New weights for existing conversions, unless a tie requires it.
- Conversion methods with a supertype parameter. Today the types must be equal.

## Decisions

### D1: The cost has four components

**This extends a central concept of the architecture**, in the way that `plan-extraction` provides for: a new preference is a new component.

| Order | Component | Better | Decides |
|---|---|---|---|
| 1 | totality | fewer | can the route throw |
| 2 | weight | lower | the shortest route |
| 3 | used declarations | more | a route that uses a declared option |
| 4 | origin | lower | the mapper itself, then the order of `uses` |

Components 3 and 4 decide only between routes with the same weight, so they never cause a detour.

*Origin.* Alternative: a weight for the position in `uses`. Rejected: an own route with two steps would tie with one step through a used type.

*Used declarations.* A default costs nothing, and it must win over the route that ignores it. This is also true if a conversion is before the target, where the weights are always equal. The count comes from the consumed inputs that each operation already states. Alternatives: a weight for the plain assignment (rejected: it does not cover the conversion), or a negative weight (rejected: weights are not negative). This component was not part of the discussion before this change. The need for it follows from the removal of `priority()`.

### D2: The receiver carries the origin

The receiver of a used type knows its position in `uses`. The engine reads the origin from the call target when it lands the operation. `MethodCandidate`, `Receiver` and the strategies do not change.

### D3: The identity of an operation includes its call target

The signature gets the call target. In addition, a second landing of the same signature with the same bound sources returns the existing operation. Without this step, the 23 repeated operations become errors.

### D4: Extraction reports ties, a stage renders them

`ExtractedPlan` collects each value of the selected plan whose lowest cost occurs more than one time. A new validation stage turns them into errors, after the check for missing plans. It uses the label, the call target and the source of each route. The errors are transient, as "no plan" is, because a later round can add a cheaper route.

```mermaid
flowchart LR
  A[strategies offer] --> B[engine lands all<br/>except hard refusals] --> C[Cost selects] --> D{one lowest?}
  D -- yes --> E[generate]
  D -- no --> F[ambiguity error]
```

### D5: Matching parameters are offers, too

`SourceCandidates` returns all matching inputs, and the engine lands one operation for each. The usual comparison finds the tie. An `@Ambient` parameter also matches by type in its own scope (`ambient-parameters`), so it can cause a tie with the mapped parameter. A `default` method resolves this. Alternative: keep the first parameter. Rejected: it is the same silent choice in a different place.

### D6: Three rules stay outside the cost

These routes are not worse, they are incorrect, so a cost cannot express them: an endless self-call, a nullable value for a non-null target, and an own abstract method that delegates to an equal used method. The third rule replaces a side effect of `applyPrecedence`. It uses the constraint mechanism of the self-call rule.

## Risks / Trade-offs

- [More ties exist, for example in Reactor or date conversions] → Task 1.1 counts them in all modules before the error exists. If a built-in tie needs a decision by the user, stop and ask.
- [A user method and a built-in conversion have the same weight] → This is not tested. Task 1.1 includes it. A user method must win, because the user wrote it.
- [Weights are floating-point numbers, so an equal sum could differ] → The weights in the repository are whole numbers. Add a unit spec for a sum in a different order.
- [More operations in the graph] → Only for equal methods and equal parameters, which are rare.

## Migration Plan

The release notes name the new error and the removal of `priority()`. No option restores the old choice.
