# Proposal

**Status: proposal only.** This change comes first, before `element-nullness`. It changes the internal model and not the behaviour: the generated code and the errors stay the same. The existing tests can thus prove that it is correct.

## Why

Percolate does much work that it does not use, and the internal model hides the cause. Measurements with a prototype showed three causes:

1. **The plan is calculated seven times.** Each stage after the expansion extracts the plan again from the graph. Two of these stages are for the debug output, and they do this also if the debug output is off.
2. **The same question is asked many times.** An element scope belongs to the operation that created it. Two operations that both ask "how does a `String` become an `Integer`?" get two scopes, and each scope is expanded separately. This is the cause of the growth with each level of nesting.
3. **The expansion creates each possible operation** before the cheapest plan is known.

Time of all stages in ms, for one mapper in a new JVM (JDK 21, median of three runs, mappers without null marking):

| Mapper | Today | One plan | + stored sort keys | + lazy search |
|---|---|---|---|---|
| `TeamMapper` | 918 | 599 | 424 | 302 |
| `List<List<List<String>>>` to the same nesting of `Integer` | 2108 | 1074 | 565 | 420 |
| four nested lists to `Set<String>` | 3918 | 1728 | 863 | 197 |

Number of operations for *n* nested lists of `String` to *n* nested lists of `Integer`:

| | n = 1 | n = 2 | n = 3 |
|---|---|---|---|
| Today | 85 | 493 | 3256 |
| Lazy search only | 42 | 205 | 972 |
| One value for each question only | 71 | 178 | 337 |
| Both | 42 | 119 | 218 |

The times show the proportion and are not a benchmark. The numbers in the row "one value for each question" and "both" come from a simulation on the complete graph. The lazy search and the single plan ran as a prototype: all 403 integration tests passed with them.

## What Changes

**Search**

- The expansion and the extraction become one search. It assumes that an open demand costs nothing, finds the cheapest plan, expands only the open demands of that plan, and repeats. It stops when the cheapest plan has no open demand.
- The search calculates the plan one time. All later stages read this plan. No stage extracts it again.
- If a method has no plan, the search expands all its demands. The errors thus stay complete.

**Model**

- A demand in an element scope is identified by its question: the source of the element, and the demanded type and nullness. Operations that ask the same question share the answer.
- A value states if it is a declared target or an intermediate value of a conversion. Today both have the same location, and several classes contain a workaround to separate them.
- The text of a type or of an identifier is not used as a key or to sort in the search. The order stays deterministic.
- Unused parts are removed: a value without a type, `Value.setTyping`, and `MapperGraph.scopeView`.
- The check for options without an effect reads the plan. Today it reads the first operation in the graph that has a matching port, also if the plan does not use it.

**No change**

- The strategies do not change. They still answer one demand at a time and do not see the graph.
- The search stays target-driven. It never starts at a source.

## Limits

- **No plan exists**: the search must expand everything. One value for each question makes this case faster too.
- **Ties**: the search must also complete each plan with an equal cost, because an ambiguity is an error.
- **Partial operations**: the cost compares the number of partial operations before the weight. A date that is parsed from a text thus needs the expansion of all date types. This is a constant number of demands (eight in the test) and does not grow with the mapper. `element-nullness` removes this case, because it makes a parse with a `format` a normal conversion.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `graph-expansion`: the end of the expansion, the order of the demands, and shared element scopes.
- `graph-model`: the identity of an element scope and of its values, the difference between a declared target and an intermediate value, and the removed parts.
- `plan-extraction`: the selection is a part of the search, and the plan is calculated one time.
- `realisation-validation`: a missing plan is known only after the complete expansion of a method.
- `directive-options`: the check reads the plan.
- `graph-debug-output`: the graph shows only the expanded part.

## Impact

- `processor`: `ExpandStage`, `ExpansionLoop`, `MapperGraph`, `Value`, `ChildScope`, `ExtractedPlan`, `CostSettler`, `TargetNames`, `MapperContext`, all validation stages, the code generation and the debug output.
- **This is a shift in the architecture.** Today the expansion has no knowledge of costs, and an element scope has exactly one owner. Code that goes from a scope to its owner must change: the self-call rule, the check for method cycles, the text of errors and the names of lambda variables.
- No change for users and for authors of strategies is planned.

## Order of the work

Each step is useful alone and can be measured alone:

1. One plan for all stages, and no text as a sort key.
2. One value for each question.
3. The lazy search.

## Questions for the design

- **What belongs to a question?** The self-call rule depends on the declared source of the binding that surrounds the element. Two bindings of one method can thus get different answers for the same types. The key must contain this difference, or the rule must move.
- **How does an operation take over a binding?** A null-safe mapping removes its rivals through a rule in the engine (`graph-expansion`, "An operation that takes over a binding is its only user"), and its child scope uses the location and the bindings of its owner. Eleven classes of the processor know this special case. An argument, as `defaultValue` uses it, can possibly replace it.
- **Who changes a weight?** The engine adds a small weight to a conversion of an argument (`OperationLander.weightOf`). The other rule is that only a strategy states a preference. Is there a form without this exception?
- **Can the search assume more than zero for an open demand?** If the source does not have the demanded type, at least one conversion is necessary. In the simulation this removed a further 10 to 25 percent of the operations. It is correct only if each conversion has a minimum weight, and this would become a rule for the authors of strategies.
- Is an option for the complete debug graph necessary?
