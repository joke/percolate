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

A result can be narrower than another declaration of the method, such as `Set<List<A>>` beside
`Collection<? extends List<A>>`. The type argument is then one level deeper in the declaration with the wildcard, because
the bound is the part of a wildcard. Percolate compares the type argument with the bound, as `TypeUse.partsAgree` does.
Without this, equal marks of the two declarations cause a copy.

### D3: `MethodCandidate.result`

`MethodCandidate` gets the field `TypeUse result`. `MethodCallBridge` gives it to `Rule.returning`. `PropertyTypes` and `GapText` use it too, so that there is one answer. The nullness is the one of the kept declaration, as today.

*Alternative: the engine replaces the result of a rule with a call.* The strategy would state a type that the engine does not use. Rejected.

*Alternative: `ResolveCtx.typeUse` knows the other declarations.* It answers a question about one declaration for each kind of member. Rejected.

### D4: The result itself

D1 is the rule for the parts. At the result itself, different marks are no mark. Percolate uses the result of a method
as it is, so the mark there is important only on a route that goes on from the result, for example from a
`@Nullable SortedMap<K, V>` into an `Optional<SortedMap<K, V>>`. With `VIEW`, percolate copies a sorted map on such a route. With no mark, it passes the map
on, as it does for the result of one declaration without a mark. A target with a mark gets a copy that refuses a
change. Both orders of the names give the same code.

*Alternative: `VIEW`, as for a part.* The result is then not used as it is. Rejected.

*Alternative: the mark of the kept declaration.* The names of the super-types then decide about the copy. Rejected.

### D5: A result that has the type of the target

Percolate does not map the parts of a method result that it can assign to the target. It uses the result as it is, as it
does for a method with one declaration. The new requirement applies where percolate maps the parts, for example a
`Set<List<A>>` into a `List<List<A>>`. The manual says this.

### D6: The class that describes the result

`CallResults` reads and combines the results. It uses the walk over the parts of `CallParameters`
(`combined`), which takes the rule for the mark at one place. Each declaration is read with the recording resolver.

## Risks / Trade-offs

- [More copies than before for one order of the names] → Only for a method with different marks in two declarations, and the copy is necessary for a correct result.
- [A strategy of a third party still reads `ResolveCtx.typeUse` for a called method] → It gets the marks of the kept declaration, as today. The manual names the new field.
