# Proposal

## Why

The unit specs have 100 % mutation coverage in four modules, but a review found about 15 cases in which percolate generates a mapper with a silent wrong result. Only mappers that were compiled and run showed them. We will now replace the selection of a mapping (types decide the structure, cost selects only between equal conversions), and we must first be able to see which behaviour stays, which changes and which is still wrong.

## What Changes

- A new table of small mappers. A test compiles each mapper with the real processor, runs it, and compares the result with the expected result.
- The expected result follows the new structure rule, not the behaviour of today. If percolate gives a different result today, the row also names the result of today. The test then fails as soon as this result changes, so the list of known differences is always correct.
- The table covers: the structure of containers, absence, the same conversion at different places, more than one method in one mapper, and declarations that must have an effect.
- A shared runner in `test-foundation` that compiles a mapper, runs it and gives its result as text.
- The rule "each end-to-end test belongs to one section of the manual" gets one exception, the behaviour matrix.
- No production code changes. No user sees a difference.

This is the first change on the branch `structure-by-type`. The next one, `conversion-goals`, implements the rule and removes the known differences. If the rule proves to be wrong, the branch can be deleted. The runner and each row that is not a known difference stay useful in that case.

## Capabilities

### New Capabilities

- `behaviour-matrix`: which behaviour the table fixes, how a row states a known difference, and what the table must not depend on.

### Modified Capabilities

- `e2e-test-architecture`: the behaviour matrix is a second, separate kind of end-to-end test beside the examples of the manual.

## Impact

- `test-foundation`: the runner.
- `strategies-builtin/src/test`: the tables, with the tag `integration`.
- `openspec/specs/e2e-test-architecture`: the Purpose paragraph also needs a manual correction, because a delta cannot change it.
- Duration of the build: small. The review compiled and ran about 158,000 mappers in 8 minutes on 16 cores. The table has less than 300.
