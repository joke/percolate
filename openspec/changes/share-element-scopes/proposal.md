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

| Mapper | Today | Shared scopes |
|---|---|---|
| one list of `String` to a list of `Integer` | 85 | 71 |
| two nested lists, same nesting in the target | 493 | 178 |
| three nested lists, same nesting in the target | 3256 | 337 |
| four nested lists to `Set<String>` | 6780 | 234 |

A second cause makes each stage slower: seven stages calculate the plan again from the graph, and the text of identifiers is built for each comparison.

Time of all stages in ms, for one mapper in a new JVM (JDK 21, median of three runs):

| Mapper | Today | One plan, stored sort keys | + shared scopes |
|---|---|---|---|
| `TeamMapper` | 918 | 438 | 324 |
| three nested lists, same nesting in the target | 2108 | 593 | 282 |
| four nested lists to `Set<String>` | 3918 | 827 | 235 |

The times show the proportion and are not a benchmark. The times with shared scopes come from an earlier variant of the prototype that created the same number of operations. All 403 integration tests passed with the prototype of this proposal.

## What Changes

**Scopes follow the elements**

- An element scope is identified by its position: the parent scope, the target in that scope, and the element of the source (type and nullness). A list in a list gives a scope in a scope.
- All operations that work on the same element use the same scope. Each operation asks the scope for the value that it needs, for example a `View` or a `Stream<View>`.
- Two targets that read the same list keep separate scopes, because an error names the target.

**A value states what it is**

- A value states if it is a declared target or an intermediate value of a conversion. Today both have the same location, and several classes contain a workaround. `JustOrEmpty` makes an offer only for a declared target, so this answer must not depend on the order of the expansion.

**One plan**

- The plan is calculated one time after the expansion. All later stages read it.
- The check for options without an effect reads the plan. Today it reads the first operation in the graph that has a matching port, also if the plan does not use it.
- The text of a type or of an identifier is not built again for each comparison. The order stays deterministic.

**Unused parts**

- A value without a type and `Value.setTyping` are removed.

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

## Impact

- `processor`: `MapperGraph`, `ChildScope`, `Value`, `Operation`, `TargetNames`, `ExtractedPlan`, `CostSettler`, `MapperContext`, `SelfCallConstraint`, `ValidateMethodCyclesStage`, the other validation stages, the code generation and the debug output.
- **This is a change in the core model.** Today an element scope has exactly one owner and one result. After this change it has one parent, and several operations and results. Code that goes from a scope to its owner must change.
- No change for users and for authors of strategies.

## Order of the work

1. One plan for all stages, and no text that is built for each comparison.
2. The difference between a declared target and an intermediate value.
3. Shared element scopes.
4. The removal of the unused parts.

## Questions for the design

- **How does an operation connect to a result in an element scope?** Today a field of the operation holds the scope, and no edge crosses the boundary (`graph-model`, "Scope tree and child-scope ownership"). With several operations for each scope, a real edge from the result to the operation is possibly cleaner: the complete graph is then connected, and the calculation of the cost treats the edge as one more input.
- **Is a scope a view of the graph?** `MapperGraph.scopeView` gives a read-only JGraphT view of one scope, but only a test uses it. The production code filters all values of the graph by their scope. Either the view becomes the one way to read a scope, or it is removed.
- **How does an operation take over a binding?** A null-safe mapping removes its rivals through a rule in the engine (`graph-expansion`, "An operation that takes over a binding is its only user"), and its child scope uses the location and the bindings of its owner. Eleven classes of the processor know this special case. An argument, as `defaultValue` uses it, can possibly replace it. In the prototype, these scopes are not shared.
- **Who changes a weight?** The engine adds a small weight to a conversion of an argument (`OperationLander.weightOf`). The other rule is that only a strategy states a preference. Is there a form without this exception?
