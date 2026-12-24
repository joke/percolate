# Proposal

**Status: proposal only.** This change comes first, before `element-nullness`. It changes the internal model and not the behaviour: the generated code and the errors stay the same. The existing tests can thus prove that it is correct.

## Why

A scope for an element belongs to the operation that created it. `map` and `flatMap` on the same list thus get two scopes for the same element, and each scope is expanded separately. This doubles at each level of nesting, and more than two operations do it. The graph follows the attempts to convert an element, and not the elements.

```
today                                   after this change

method                                  method
  +-- map      -> List<Person>            +-- element: List<Person>
  |     +-- map      -> Person                  +-- element: Person
  |     +-- flatMap  -> Person
  +-- flatMap  -> List<Person>
        +-- map      -> Person
        +-- flatMap  -> Person
```

Number of operations, for mappers without null marking:

| Mapper | Today | After this change |
|---|---|---|
| one list of `String` to a list of `Integer` | 85 | 79 |
| two nested lists, same nesting in the target | 493 | 218 |
| three nested lists, same nesting in the target | 3256 | 433 |
| four nested lists to `Set<String>` | 6780 | 322 |

A second cause makes each stage slower: seven stages calculate the plan again from the graph, and the text of identifiers is built for each comparison.

Time of all stages in ms, for one mapper in a new JVM (JDK 21, median of three runs):

| Mapper | Today | One plan, stored sort keys | After this change |
|---|---|---|---|
| `TeamMapper` | 918 | 438 | 346 |
| three nested lists, same nesting in the target | 2108 | 593 | 316 |
| four nested lists to `Set<String>` | 3918 | 827 | 259 |

The times show the proportion and are not a benchmark. All 403 integration tests passed with the prototype.

## What Changes

**Scopes follow the elements**

- An element scope is identified by its position: the parent scope, the target in that scope, and the element of the source (type and nullness). A list in a list gives a scope in a scope.
- All operations that work on the same element use the same scope. Each operation asks the scope for the value that it needs, for example a `View` or a `Stream<View>`.
- Two targets that read the same list keep separate scopes, because an error names the target.
- An edge connects a result in an element scope to each operation that needs it. The levels of nesting are thus connected in the graph.
- A scope is read through a view of the graph. All changes go to the complete graph.

**A value states what it is**

- A value states if it is a declared target or an intermediate value of a conversion. Today both have the same location, and several classes contain a workaround. `JustOrEmpty` makes an offer only for a declared target, so this answer must not depend on the order of the expansion.

**One plan**

- The plan is calculated one time after the expansion. All later stages read it.
- The check for options without an effect reads the plan. Today it reads the first operation in the graph that has a matching port, also if the plan does not use it.
- The text of a type or of an identifier is not built again for each comparison. The order stays deterministic.

**Unused parts**

- A value without a type, `Value.setTyping` and `MapperGraph.valuesIn` are removed.

**No change**

- The strategies, the costs and the direction of the search do not change. The complete graph is still expanded.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `graph-model`: the identity of an element scope, its relation to the operations that use it, the difference between a declared target and an intermediate value, and the removed parts.
- `graph-expansion`: operations share an element scope.
- `plan-extraction`: the plan is calculated one time, and a scope can have more than one result.
- `directive-options`: the check reads the plan.
- `container-expansion`: an edge crosses the boundary of an element scope.
- `expansion-test-harness`: the same rule in the checks of the tests.
- `graph-debug-output`: the edge between two scopes is in no file, and a file name does not refer to an owner of a scope.
- `ambient-parameters`: the rule that no edge crosses a scope is limited to edges that feed a port.
- `source-path-resolution`: a scope is created for the first operation that uses it, and not for its owner.
- `code-generation`: each operation renders its own lambda, also if several operations use one scope.

## Impact

- `processor`: `MapperGraph`, `ChildScope`, `Value`, `Operation`, `TargetNames`, `ExtractedPlan`, `CostSettler`, `MapperContext`, `SelfCallConstraint`, `ValidateMethodCyclesStage`, the other validation stages, the code generation and the debug output.
- **This is a shift in the architecture.** Today an element scope has exactly one owner and one result, and no edge crosses its boundary. After this change it has one parent, several operations and several results, and exactly one kind of edge crosses the boundary. Code that goes from a scope to its owner must change.
- No change for users and for authors of strategies.

## Out of scope

Two places where the engine influences the selection stay as they are: a null-safe mapping removes its rivals, and a conversion of an argument gets a small additional weight. A change there can select a different plan, and this change has no visible effect.
