# Design

## Context

See proposal.md for the motivation. Four places decide outside the cost today:

1. `CallableMethodFilter.applyPrecedence` drops a used method with the signature of an earlier method.
2. `SpecDeduplicator` does not include the call target. Two methods with one name on different receivers become one operation.
3. `NullnessCrossing` has `priority() = -1`, so the default wins over a plain assignment with the same weight.
4. `ExtractedPlan` resolves an equal cost with `Operation.getSeq()`, which is the creation order.

The selection of a parameter by its type was a fifth place. `associate-by-name` removes it.

`ExtractedPlan` also has an error. It calculates the cost with a recursion and keeps each result. A value that is still in progress counts as unreachable, and this temporary result is kept for the values that depend on it. In a test graph with `A <- B`, `A <- leaf` and `B <- A`, the plan costs 21 if `B` is read first, and there is no plan if `A` is read first. It also affects real mappers. In `@NullMarked` code, `List<Long> t(int)` gave a stream of an `Optional`, although the unmarked code gave the shorter `List.of(…)`. The redesign of `make-nullness-explicit` adds more cycles.

A prototype contained `associate-by-name` and the decisions D1 (without the origin), D4 and D7. All integration tests passed. It counted the producers with the lowest cost for 809 values in the plans of these tests:

| Producers with the lowest cost | Values |
|---|---|
| one | 698 |
| the same operation, landed again | 103 |
| conversion inside an `Optional` or a `Mono`, against conversion after the change to a stream | 4 |
| `X.builder(…)` against `new XBuilder(…)` | 3 |
| own method against used method | 1 |

Task 1.1 repeated the count on the code after `associate-by-name`, with approximately 130 more mappers, each in marked and unmarked code. D8 lists each kind of tie and its solution.

## Goals / Non-Goals

**Goals:**
- One place that selects: the comparison of `Cost`.
- No silent choice.
- A cost that a search can use to stop early (`expand-lazily`).

**Non-Goals:**
- New weights for existing conversions, unless a tie requires it (D8).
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

The receiver of a used type knows its position in `uses`. `Operation` reads the origin from its call target. For this, `FieldReceiver` is now in the package `model`, which the graph can read. `MethodCandidate`, `Receiver` and the strategies do not change.

A method that a type inherits two times, for example through two interfaces, is one candidate. The filter compares the receiver, the name and the signature. This is not a selection, because both calls are the same call.

### D3: The identity of an operation includes its call target

The signature gets the call target and the weight. Without the weight, two offers that differ only in their weight would be one offer, and the first one would win. In addition, `MapperGraph` finds an operation again: a second landing of the same signature with the same bound sources returns the existing operation. Without this step, the 103 repeated operations become errors.

### D4: A default is an assembly with one argument

A declared default costs nothing, and it must win over each route that ignores it. A cost cannot express this. The solution is the same as for `using` in `add-using-method`: the declared source belongs to an argument, not to the target.

```mermaid
flowchart LR
  S["source p.name"] --> A["argument, can be null"] --> C["coalesce with the default"] --> T["target name"]
  S -. "not available" .-> T
```

The target has no source, so each route without the default has nothing to read. Conversions before and after the coalesce stay possible. `format` and `zone` are attached to the target and to the argument, because the conversion can be on each side. A use on one side is sufficient. The engine does not learn about defaults.

A conversion before and a conversion after the coalesce would often tie. The engine adds one `TIE_BREAK` to each conversion that makes an argument, so the default comes first. An operation without a weight gets no addition.

`MapDirectiveReader` binds the target without a source and with the input `defaultValue`, and it binds the argument with the source. `NullnessCrossing` offers the coalesce with a sub-target port, one offer for a scalar and one for an `Optional`. `Port.argument(…)` creates this port. The name of the argument is not a valid Java identifier. The declared children that a strategy sees do not contain it, because a call of a conversion method after the coalesce is valid only for a target without children.

Without a default, `NullnessCrossing` offers `requireNonNull` only one time, for a value that the engine binds or creates. The second offer of today is always equal to it.

Alternatives: a constraint that requires the use of the default. Rejected: it also refuses the conversions before and after the coalesce. A weight for the plain assignment. Rejected: it does not cover a conversion.

### D5: Extraction reports ties, a stage renders them

`ExtractedPlan` collects each value of the selected plan whose lowest cost occurs more than one time. A producer whose own cheapest plan contains the value is not an alternative and is not counted. A new validation stage turns the ties into errors, after the check for missing plans. It uses the label and the call target of each route. The errors are transient, as "no plan" is, because a later round can add a cheaper route. A transient error has the mapper type as its position, so its text names the method and the target.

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

### D8: Each tie between built-in strategies has a solution

The weights were too small to insert a value between two of them. All weights of the SPI are now multiplied by 1000, and a new weight `TIE_BREAK` (10) is much smaller than one step. It separates routes with the same number of steps, and it never causes a detour. This changes the published constants. The SPI has no users outside this repository yet.

| Weight | Value |
|---|---|
| `NOOP` | 0 |
| `TIE_BREAK` | 10 |
| `METHOD` | 990 (`STEP - TIE_BREAK`) |
| `STEP`, `STEP_GETTER` | 1000 |
| `STEP_METHOD`, `COPY`, `CONTAINER` | 2000 |
| `STEP_FIELD`, `EXPENSIVE` | 3000 |

| Tie | Solution |
|---|---|
| a conversion method against a built-in conversion | The method wins, because the author wrote it: `METHOD` is lower than `STEP`. |
| a conversion inside an `Optional` or a `Mono`, against a conversion after the change to a stream | The map of a stream costs one `TIE_BREAK` more, so the conversion stays inside. |
| `map` against `flatMap` for nested containers | `flatMap` costs two `TIE_BREAK`, so the structure of the source stays. |
| the four conventions for a builder | Each convention has a rank of its own: fluent, protobuf, side-located, `with`. This is the order of today. |
| one value to a stream through a `List`, a `Set` or an `Optional` | A new strategy `StreamOf` makes `Stream.of(x)` or `Stream.ofNullable(x)` in one step, as handwritten code does. |
| a text and an `Instant` with a `format`, five equal routes | `TemporalFormat` has a direct step that uses the zone of the binding. |
| a default, and `requireNonNull` landed two times | D4 |

**These ties stay, and they become errors.** The source and the target do not contain the answer:

- `List<List<String>>` from `Set<UUID>`: one list for each element, or one list with all elements.
- `Optional<Optional<String>>` from `Optional<UUID>`: an empty outer or an empty inner `Optional`.
- Two conversion methods of the author with the same number of steps.

The order of two steps in one plan makes the first two cases different, and a sum of weights cannot see it. A conversion method for the pair solves each case.

*Generated code that changes*: `Stream.ofNullable(x)` replaces `Optional.ofNullable(x).stream()`, a `format` for an `Instant` uses `DateTimeFormatter`, and `Mono<A>` to `Flux<B>` gives `mono.map(…).flux()` in place of `mono.flux().map(…)`. The behaviour is the same, with one exception: a pattern without a time no longer parses a text to an `Instant`. The old route went through `java.util.Date`, which adds a time without an error. The two classes also give some pattern letters a different meaning, for example `u`.

### D9: Grounding uses only the declared source

A strategy with a type variable, for example the map of a container, gets concrete types from the sources. The engine offered the types of all sources in the scope. With the offers of a default and of `StreamOf`, unrelated containers of one mapper produced types for each other, and the expansion did not end. A demand now offers only the type of its own source: the source of its binding, or the implicit source of a return value. This is the rule of `associate-by-name`: names decide the source, types decide only the conversion.

### D10: The cheapest accessor continues a path

A getter, a method and a field can have the same name and different types. The descent continues with one of them. It used the accessor of the strategy that was asked first. It now uses the accessor with the lowest weight, which is the getter.

## Risks / Trade-offs

- [A tie exists that no test covers] → It becomes a compile error for a user. Task 1.1 adds a test mapper for a user method against a built-in conversion with the same types. A user method must win, because the user wrote it.
- [A changed weight selects a different plan in other places] → The integration suites compare the generated code. Stop and ask if a fixture changes.
- [An error shows the internal name of the argument] → The task for D4 tests the text of each error for a default.
- [Weights are floating-point numbers, so an equal sum could differ] → The weights in the repository are whole numbers. Add a unit spec for a sum in a different order.
- [More operations in the graph] → Only for equal methods, which are rare.

## Migration Plan

The release notes name the new error and the removal of `priority()`. No option restores the old choice.
