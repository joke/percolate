# Proposal

## Why

A target can silently get its value from the source of a different binding. For `@Map(target = "b", source = "s.x")`, the generated code can use `s.getName()`, because `name` already has the correct type and costs less than the conversion of `x`. There is no error, and the result depends on the order of the constructor parameters.

## What Changes

- A target with a declared source uses only that source. A source of a different binding or a different parameter is not a candidate.
- A target with a `constant`, and a nested target without its own source, use no source at all.
- The return value of a mapper method, and an element of a container, still use the parameters or the element.
- **BREAKING** (behaviour): a mapper without a conversion for the declared source now fails to compile. Before, it could compile with an incorrect value.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `graph-expansion`: the binding of a target selects its source, not the cost.

## Impact

- `processor`: the source selection in `SourceCandidates` and `PortSourceResolver`. The SPI signatures do not change.
- Users: generated code changes where it was incorrect. No SPI author must change code.
- `refuse-endless-self-calls` and `guard-nullable-results` depend on this change.
