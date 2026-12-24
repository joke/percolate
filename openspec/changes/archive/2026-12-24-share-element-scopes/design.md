# Design

## Context

See proposal.md for the motivation. These facts of the code control the design:

- The graph is one JGraphT graph for each mapper. It is append-only, and each value and operation knows its scope.
- A `ChildScope` holds its operation, and the operation holds the `ChildScope`. No edge connects the two levels.
- The expansion never searches the graph by scope. It uses the declared inputs of a scope. Only the debug output selects vertices by scope.
- A JGraphT view cannot add a vertex to its base graph. This was tested for `AsSubgraph` and `MaskSubgraph`.

A prototype contains the decisions D1 to D5 in a simple form. All 403 integration tests passed without a change to a test. The generated code and the errors of seven examined mappers were the same as before. The unit tests, PMD and the mutation tests did not run on the prototype.

## Goals / Non-Goals

**Goals:**
- The levels of nesting are a part of the graph, and the scope tree follows the elements.
- Each answer about a value comes from the value itself, not from the operations that use it at that time.
- All stages after the expansion read the same plan.

**Non-Goals:**
- A different plan for any mapper. Two exceptions in the engine thus stay: the null-safe mapping removes its rivals, and the conversion of an argument gets a small additional weight. A change to one of them can select a different plan.
- The nullness of elements. `element-nullness` extends the key of a scope and of a value.
- A smaller search. `expand-lazily` keeps this idea.

## Decisions

### D1: A scope is one element at one position

The identity of an element scope has these parts:

| Part | Reason |
|---|---|
| parent scope | A list in a list gives a scope in a scope. |
| path of the target in the parent scope | Two targets that read the same list have different names in errors, and can have different declared sources. |
| type and nullness of the element | A container of another author can offer more than one kind of element. |

The path is the declared path, and not the intermediate value where the operation lands. Thus `map` for a `Stream` and a mapping for a `List` find the same scope.

The scope does not know the operations that use it. It gets its parent and its target when it is created, and it does not change later. The code that asked for the owner uses these parts:

- An error names the target of the scope: "an element of the target 'xs'".
- The self-call rule goes to the parent until it finds the declared source.

The graph creates each scope and has exactly one object for each identity, as it does for a value. The prototype showed the reason: the code generation finds a lambda variable by the object of its scope, and failed when two equal objects existed.

The scope of a null-safe mapping also has the source that it stands for in its identity. It keeps the bindings of its parent, as today.

**Alternatives:**
- *Identity by the declared target and the element type, without nesting*: it gives the same number of operations, but a scope then has no clear parent.
- *The operation as the owner (today)*: this is the cause of the growth.

### D2: An edge connects the levels

**This is a shift in the architecture.** Today no edge crosses the boundary of a scope. After this change, exactly one kind of edge does: from the result in an element scope to the operation in the parent scope that needs it.

```mermaid
flowchart LR
  subgraph method["method scope"]
    S["s: List of Person"] --> M["map"] --> R["Stream of View"]
    S --> F["flatMap"] --> R
    subgraph element["element scope"]
      P["person"] --> N["new View"] --> V["View"]
      P --> O["..."] --> SV["Stream of View"]
    end
    V == "element edge" ==> M
    SV == "element edge" ==> F
  end
```

- The new kind of `Dep` has no name of a port. The graph accepts it only from a scope to its direct parent, and rejects every other edge that crosses a boundary.
- An operation has at most one element edge. The operation has no field for a scope any more. The scope is the scope of the result.
- The cost of the result is one more input of the operation. The rule for the cost does not change, but it needs no special case for a scope.
- To go out of a scope, a stage follows the edge. Nothing is copied between the levels.

**Alternatives:**
- *A field in the operation and a table from a result to its operations*: it works, but the graph is then not complete, and each algorithm needs the table.
- *One graph for each scope*: the plan and its cost go through all levels, so each algorithm would have to connect the graphs again.

### D3: A scope is read through a view

`scopeView` is the only way to select a part of the graph by scope. It is live and read-only: a new vertex is visible immediately, and the element edges are not visible, because one of their ends is outside the scope. All changes go to the complete graph.

Today its only user in the production code is the debug output, which copies the vertices and edges of a scope by hand. It uses the view after this change. The unused `valuesIn` is removed.

**Alternative:** *`AsSubgraph`*. It is a separate selection that someone must keep up to date. The scope of a vertex already contains this information.

### D4: A value is a declared target or a step

A target location states if it is declared or a step of a conversion. This is a part of the identity of a value.

| Origin of the demand | Kind |
|---|---|
| return value of a method | declared |
| member or argument of an assembly | declared |
| result in an element scope | declared |
| input of a conversion that has no source yet | step |

`declaredTarget()` of a demand reads this fact. Today the engine derives it from the operations that use the value at the time of the question. With shared values, this answer could change with the order of the expansion.

This decision costs a part of the advantage, because a declared value and a step with the same type are now two values. See the measurements below.

**Alternative:** *a step uses the declared value if it has the same type and place*. The graph is smaller, but a strategy could then make an offer for a step that it makes only for a declared target. `JustOrEmpty` has this difference to prevent the loss of empty elements.

### D5: One stage calculates the plan

A new stage after the expansion extracts the plan and stores it in the `MapperContext`. All later stages read it from there, and only this stage calls the extraction. The stages for the debug output do not calculate anything.

The check for options without an effect follows the selected operations from the return value to the target. A target that is not in the plan has no operation that uses the option, so the option has no effect. This is the same error as today.

**Alternative:** *the graph stores the plan*. The graph is then not independent of the selection.

### D6: A value has its type from the start

A value gets its type and nullness when it is created. The `Optional` fields and `setTyping` are removed. The identifiers of values, operations and scopes thus cannot change, and are built one time.

## Measurements

Prototype with D1 to D5, mappers without null marking, JDK 21:

| Mapper | Operations today | D1 only | D1 and D4 |
|---|---|---|---|
| one list, same nesting in the target | 85 | 71 | 79 |
| two nested lists, same nesting in the target | 493 | 178 | 218 |
| three nested lists, same nesting in the target | 3256 | 337 | 433 |
| four nested lists to `Set<String>` | 6780 | 234 | 322 |

Time of all stages in ms, new JVM, median of three runs:

| Mapper | Today | D5 and D6 | All decisions |
|---|---|---|---|
| `TeamMapper` | 918 | 438 | 346 |
| three nested lists, same nesting in the target | 2108 | 593 | 316 |
| four nested lists to `Set<String>` | 3918 | 827 | 259 |

The columns come from different runs of the measurement, so small differences have no meaning.

### Final implementation

The same mappers with the finished change, against `main`. JDK 21, new JVM, median of three runs. The time is the time in `process` of the annotation processor, so it also contains the few steps around the stages. The operations are the boxes in the `full` debug output.

| Mapper | Operations, `main` | Operations, this change | ms, `main` | ms, this change |
|---|---|---|---|---|
| one list, same nesting in the target | 85 | 79 | 305 | 202 |
| two nested lists, same nesting in the target | 493 | 218 | 663 | 243 |
| three nested lists, same nesting in the target | 3256 | 433 | 2116 | 302 |
| four nested lists to `Set<String>` | 6780 | 322 | 3952 | 250 |
| `TeamMapper` | 699 | 458 | 885 | 359 |

The generated code of these five mappers is the same, byte for byte.

## Risks / Trade-offs

- [The order of the identifiers changes, because a scope has a new text. The order has an effect on names in the generated code] → The examined mappers had the same code. The integration tests compare the code of more mappers.
- [Two operations of one plan can use the same scope, and each of them renders its own lambda] → The names of local variables are unique in a method. A unit test must cover this case.
- [The check for method cycles asks if an element comes from a part of the source, and a scope can now have several operations] → All operations at one target have the same declared source. The check uses the selected operations.
- [About 16 unit specifications create a scope or an operation directly] → They change together with the model. The integration tests do not change, and prove the behaviour.
- [The two exceptions in the engine stay, and with them the special case of the null-safe mapping] → They are recorded here. A separate change can examine them, because it can have a visible effect.

## Migration Plan

No migration for users or for authors of strategies. Each step below leaves all tests green and can be reverted alone:

1. D5 and D6: one plan, and fixed identifiers.
2. D4: declared targets and steps.
3. D2: the element edge, while each scope still belongs to one operation.
4. D1: the identity of a scope.
5. D3: the debug output uses the view, and the unused parts are removed.
