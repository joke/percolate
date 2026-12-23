# Design

## Context

See proposal.md for the motivation. Four places decide outside the cost today:

1. `CallableMethodFilter.applyPrecedence` drops a used method with the signature of an earlier method.
2. `SpecDeduplicator` does not include the call target. Two methods with one name on different receivers become one operation.
3. `NullnessCrossing` has `priority() = -1`, so the default wins over a plain assignment with the same weight.
4. `ExtractedPlan` resolves an equal cost with `Operation.getSeq()`, which is the creation order.

The selection of a parameter by its type was a fifth place. `associate-by-name` removes it.

`ExtractedPlan` also has an error. It calculates the cost with a recursion and keeps each result. A value that is still in progress counts as unreachable, and this temporary result is kept for the values that depend on it. In a test graph with `A <- B`, `A <- leaf` and `B <- A`, the plan costs 21 if `B` is read first, and there is no plan if `A` is read first. No real mapper with this problem is known. The redesign of `make-nullness-explicit` adds more cycles.

A prototype contained `associate-by-name` and the decisions D1 (without the origin), D4 and D7. All integration tests passed. It counted the producers with the lowest cost for 809 values in the plans of these tests:

| Producers with the lowest cost | Values |
|---|---|
| one | 698 |
| the same operation, landed again | 103 |
| conversion inside an `Optional` or a `Mono`, against conversion after the change to a stream | 4 |
| `X.builder(…)` against `new XBuilder(…)` | 3 |
| own method against used method | 1 |

## Goals / Non-Goals

**Goals:**
- One place that selects: the comparison of `Cost`.
- No silent choice.
- A cost that a search can use to stop early (`expand-lazily`).

**Non-Goals:**
- New weights for existing conversions, unless a tie requires it.
- Conversion methods with a supertype parameter. Today the types must be equal.
- New rules for nullness (`make-nullness-explicit`).

## Decisions

### D1: The cost has three components

**This extends a central concept of the architecture**, in the way that `plan-extraction` provides for: a new preference is a new component.

| Order | Component | Better | Decides |
|---|---|---|---|
| 1 | totality | fewer | can the route throw |
| 2 | weight | lower | the shortest route |
| 3 | origin | lower | the mapper itself, then the order of `uses` |

The origin decides only between routes with the same weight, so it never causes a detour. Alternative: a weight for the position in `uses`. Rejected: an own route with two steps would tie with one step through a used type.

**Rule for each component: an additional operation never makes a plan cheaper.** D7 needs this rule.

An earlier version of this design had a fourth component, "more used declarations win", so that a default wins over a plain assignment. It breaks this rule: a coalesce with the weight 0 makes the plan cheaper, and in a cycle without weight the cost has no minimum. D4 replaces it.

### D2: The receiver carries the origin

The receiver of a used type knows its position in `uses`. The engine reads the origin from the call target when it lands the operation. `MethodCandidate`, `Receiver` and the strategies do not change.

### D3: The identity of an operation includes its call target

The signature gets the call target. In addition, a second landing of the same signature with the same bound sources returns the existing operation. Without this step, the 103 repeated operations become errors.

### D4: A default is an assembly with one argument

A declared default costs nothing, and it must win over each route that ignores it. A cost cannot express this. The solution is the same as for `using` in `add-using-method`: the declared source belongs to an argument, not to the target.

```mermaid
flowchart LR
  S["source p.name"] --> A["argument, can be null"] --> C["coalesce with the default"] --> T["target name"]
  S -. "not available" .-> T
```

The target has no source, so each route without the default has nothing to read. Conversions before and after the coalesce stay possible. `format` and `zone` belong to the argument. The engine does not learn about defaults.

`MapDirectiveReader` binds the target without a source and with the input `defaultValue`, and it binds the argument with the source. `NullnessCrossing` offers the coalesce with a sub-target port, one offer for a scalar and one for an `Optional`. The name of the argument is not a valid Java identifier. The declared children that a strategy sees do not contain it, because a call of a conversion method after the coalesce is valid only for a target without children.

Without a default, `NullnessCrossing` offers `requireNonNull` only one time, for a value that the engine binds or creates. The second offer of today is always equal to it.

Alternatives: a constraint that requires the use of the default. Rejected: it also refuses the conversions before and after the coalesce. A weight for the plain assignment. Rejected: it does not cover a conversion.

### D5: Extraction reports ties, a stage renders them

`ExtractedPlan` collects each value of the selected plan whose lowest cost occurs more than one time. A producer whose own cheapest plan contains the value is not an alternative and is not counted. A new validation stage turns the ties into errors, after the check for missing plans. It uses the label and the call target of each route. The errors are transient, as "no plan" is, because a later round can add a cheaper route.

```mermaid
flowchart LR
  A[strategies offer] --> B[engine lands all<br/>except hard refusals] --> C[Cost selects] --> D{one lowest?}
  D -- yes --> E[generate]
  D -- no --> F[ambiguity error]
```

### D6: Two rules stay outside the cost

These routes are not worse, they are incorrect, so a cost cannot express them: an endless self-call, and an own abstract method that delegates to an equal used method. The second rule replaces a side effect of `applyPrecedence`. It uses the constraint mechanism of the self-call rule. The rule for a nullable result stays as it is until `make-nullness-explicit`.

### D7: The extraction settles values in the order of their cost

The extraction starts at the leaves and at the operations without an input. It always settles the value with the lowest open cost. An operation gets a cost when all its inputs are settled, and it then offers this cost to its output. A child scope is one more input of its operation. A value that is never settled is unreachable.

This is the algorithm of Dijkstra for operations with more than one input (Knuth, 1977). It is correct for cycles because of the rule in D1. Each value and each operation is examined one time.

Alternative: do not keep a result that depends on a value in progress. Rejected: the time can grow exponentially with the number of cycles.

### D8: The ties between built-in strategies get a weight

- *Containers*: the conversion inside a single-value container (`Optional`, `Mono`) and the conversion after the change to a stream are equal in both steps. One of them gets a higher weight.
- *Builders*: a static factory method and a constructor of the builder both start the same builder. One of them gets a higher weight.

In each case the weight is selected so that the generated code of today does not change.

## Risks / Trade-offs

- [A tie exists that no test covers] → It becomes a compile error for a user. Task 1.1 adds a test mapper for a user method against a built-in conversion with the same types. A user method must win, because the user wrote it.
- [A changed weight selects a different plan in other places] → The integration suites compare the generated code. Stop and ask if a fixture changes.
- [An error shows the internal name of the argument] → The task for D4 tests the text of each error for a default.
- [Weights are floating-point numbers, so an equal sum could differ] → The weights in the repository are whole numbers. Add a unit spec for a sum in a different order.
- [More operations in the graph] → Only for equal methods, which are rare.

## Migration Plan

The release notes name the new error and the removal of `priority()`. No option restores the old choice.
