# Proposal

**Status: an idea for later.** It is not planned for 2.0.0. Do not start it without a mapper that is too slow after `share-element-scopes`.

## Why

Percolate creates each possible operation before the cheapest plan is known. A lazy search expands only the demands that can be a part of the cheapest plan.

The first measurements showed a large advantage. Most of it came from duplicated element scopes, and `share-element-scopes` removes these. The remaining advantage is small.

Time of all stages in ms, for one mapper in a new JVM (JDK 21, median of three runs). All columns contain the single plan and the stored sort keys:

| Mapper | Not shared | Shared scopes | Shared scopes and lazy search |
|---|---|---|---|
| `TeamMapper` | 438 | 324 | 293 |
| three nested lists, same nesting in the target | 593 | 282 | 274 |
| four nested lists to `Set<String>` | 827 | 235 | 200 |
| three nested lists, no plan exists | 382 | 183 | 210 |

The differences between the last two columns are near the accuracy of the measurement. The prototype of the lazy search was not optimised.

**Measured again on 2026-12-24, after `element-nullness`.** With `percolate.nullness.default=nullable`, nested lists had an exponential number of operations. The rule "the elements of a container wait until it can be opened" removes this. The lazy search alone does not. Operations for each variant:

| Mapper | Neither | Elements wait | Lazy search | Both |
|---|---|---|---|---|
| five nested lists, with the option | 24388 | 2322 | 3440 | 3440 |
| five nested lists, with the option, no plan exists | 24133 | 2294 | 24133 | 3742 |
| five nested lists, without the option | 1011 | 1011 | 566 | 566 |
| `TeamMapper`, without the option | 458 | 458 | 168 | 168 |

The prototype of the lazy search calculated all costs again in each step, so its times say little: it was faster by at most 40 ms for small mappers, and up to three times slower for nested lists. The generated code was the same for all variants. The rule about the elements needs no costs, and it stays useful with a lazy search.

## What Changes

- The expansion and the extraction become one search. It assumes that an open demand costs nothing, finds the cheapest plan, expands only the open demands of that plan, and repeats. It stops when the cheapest plan has no open demand.
- If a method has no plan, the search expands all its demands. The errors thus stay complete.
- The search stays target-driven, and the strategies do not change.

The prototype gave the same generated code for all examined mappers, and all 403 integration tests passed.

## Limits

- **No plan exists**: the search must expand everything, and was then slower than the complete expansion.
- **Ties**: the search must also complete each plan with an equal cost, because an ambiguity is an error.
- **Partial operations**: the cost compares their number before the weight, so the search must first examine all routes without them. After `element-nullness`, this applies only to blocking reads.
- **Debug output**: the graph shows only the expanded part.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `graph-expansion`: the end of the expansion and the order of the demands.
- `plan-extraction`: the selection is a part of the search.
- `realisation-validation`: a missing plan is known only after the complete expansion of a method.
- `graph-debug-output`: the graph shows only the expanded part.

## Impact

- `processor`: the expansion, the calculation of the cost, the validation and the debug output.
- **This is a shift in the architecture.** Today the expansion has no knowledge of costs.

## Questions

- Can the search assume more than zero for an open demand? If the source does not have the demanded type, at least one conversion is necessary. In a simulation this removed a further 10 to 25 percent of the operations. It is correct only if each conversion has a minimum weight, and this would become a rule for the authors of strategies.
- Is an option for the complete debug graph necessary?
