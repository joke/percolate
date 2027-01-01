# Design

## Context

See `proposal.md` for the reasons. This design depends on the changes `agree-parameter-marks-of-called-methods` and `refuse-unclear-calls-of-shared-methods`. After them, percolate has all declarations of a called method when it describes a candidate, and `MethodCandidate` has the fields `method`, `receiver`, `parameters` and `unnamed`.

The parameters of a candidate have a complete `TypeUse`. The result has none: `MethodCallBridge`, `PropertyTypes` and `GapText` read it through `ResolveCtx.typeUse(returnType, method)`. This question sees one element, so it cannot know the other declarations.

The change adds one field to a class of the SPI. It is no shift in the architecture: it applies to the result what is true for the parameters already.

```mermaid
flowchart LR
    D[All declarations of one method] --> C{Equal marks<br/>at the place?}
    C -- yes --> M[this mark]
    C -- no --> V[VIEW: always copied]
    M --> R["MethodCandidate.result"]
    V --> R
    R --> B[MethodCallBridge]
```

## Goals / Non-Goals

**Goals:**

- The names of the super-types do not decide if a part of a result is copied.
- A strategy reads no declaration of a called method.

**Non-Goals:**

- No comparison of the marks of the result itself.

## Decisions

### D1: Different marks become a view

The result is a source, so a part without a mark is not the careful answer. Percolate passes on a part without a mark to a target without a mark, and the part can refuse a change, because one declaration says so. A part with the mark `UNMODIFIABLE` is passed on to a target with a mark, and it can change, because the other declaration does not exclude it.

`VIEW` says both: the value refuses a change, and its content can change. Percolate never passes on such a part, and it makes a copy for each target. So this value needs no new case in a strategy.

| Declarations at one place | The mark of the result |
|---|---|
| all equal | this mark |
| different | `VIEW` |

*Alternative: the rule for a parameter, which drops the mark.* See above: a target without a mark can then get a part that refuses a change. Rejected.

*Alternative: an error.* A copy satisfies each target, so there is no reason to refuse the call. Rejected.

### D2: The positions of the parts

The result types can be different, for example `Collection<List<A>>` and `List<List<A>>`. The parts are compared by their position. If another declaration has no part at a position, it has no mark there. In rare cases, two types have their type arguments in a different order. The result is then an unnecessary copy and no wrong value.

### D3: `MethodCandidate.result`

`MethodCandidate` gets the field `TypeUse result`. `MethodCallBridge` gives it to `Rule.returning`. `PropertyTypes` and `GapText` use it too, so that there is one answer. The nullness is the one of the kept declaration, as today.

*Alternative: the engine replaces the result of a rule with a call.* The strategy would state a type that the engine does not use. Rejected.

*Alternative: `ResolveCtx.typeUse` knows the other declarations.* It answers a question about one declaration for each kind of member. Rejected.

## Risks / Trade-offs

- [More copies than before for one order of the names] → Only for a method with different marks in two declarations, and the copy is necessary for a correct result.
- [A strategy of a third party still reads `ResolveCtx.typeUse` for a called method] → It gets the marks of the kept declaration, as today. The manual names the new field.
