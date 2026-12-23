# Proposal

**Status: an idea for later.** This change has only a proposal. Do not start it before `select-by-cost-only` is archived.

## Why

The expansion creates each possible operation before the plan extraction selects the cheapest plan. Most of this work is not used. For the example mapper `TeamMapper`, the graph has 1,797 operations and the plan uses 23 of them. The expansion took 411 ms and the extraction 9 ms. These numbers are from one run of a prototype, so they show the proportion and are not a benchmark.

The graph becomes larger with each strategy and with each nullable value. An expansion that stops when the cheapest plan is known makes the compile time depend on the plan, and not on the number of possibilities.

## What Changes

- The expansion and the extraction become one search. The search expands the open demand with the lowest possible cost first.
- The search of a method stops when no open demand can give a plan with a lower or an equal cost. This is safe and not an assumption, because a weight is never negative: a partial plan can only become more expensive.
- The generated code and the errors do not change.
- Strategies do not change. They still answer one demand at a time and do not see the graph.
- The debug graph shows only the expanded part. An option for the complete graph is an open question.

## Limits

- **No plan exists**: the search must expand everything, because only then the error is correct. A mapper with an error does not become faster.
- **Ties**: the search must also complete each plan with an equal cost, because an ambiguity is an error after `select-by-cost-only`.
- **Free operations**: an operation with the weight 0 does not increase the cost, so it does not help to stop. The crossings of `make-nullness-explicit` can be free.
- **Partial operations**: the cost compares the number of partial operations before the weight. If the best plan contains one, the search must examine all plans without one.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `graph-expansion`: the end of the expansion, and the order of the demands.
- `plan-extraction`: the selection is a part of the search.
- `realisation-validation`: a missing plan is known only after the complete expansion.
- `graph-debug-output`: the graph is not complete.

## Impact

- `processor`: `ExpandStage`, `ExpansionLoop`, `ExtractedPlan` and the debug output. **This is a shift in the architecture**: today the expansion has no knowledge of costs, and the extraction is a separate step on a complete graph.
- No change for users and for authors of strategies is planned.

## Prerequisites

- `select-by-cost-only`: only the cost selects a plan. A selection by priority or by creation order needs all operations.
- A correct extraction for cycles. If two values can produce each other, the extraction of today can miss a plan. The result depends on the order of the visits. A small test graph showed this; a real mapper did not. The correction is planned for `select-by-cost-only`.

## Questions for the design

- Does a simpler step give most of the gain? Examples are a cache for type queries, or fewer offers from the container strategies.
- How much of the 411 ms is the expansion itself, and how much are the first calls of the Java compiler? A benchmark must answer this before the design starts.
- How does the search calculate the lowest possible cost of an operation with more than one port, if some of its ports are not expanded?
