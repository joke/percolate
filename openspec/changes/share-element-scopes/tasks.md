# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. This change has no visible effect: **do not change an integration test. Stop and ask if one fails.** Each group ends with all tests green, and can be committed alone.

## 1. One plan and fixed identifiers

- [x] 1.1 Add a stage after `ExpandStage` that extracts the plan and stores it in the `MapperContext` (design D5). Verify with a unit spec for a context with a graph and for a context without one.
- [x] 1.2 Let all validation stages, the code generation and the dump stages read the stored plan. Verify with their unit specs, and verify with a search that only the new stage calls `ExtractedPlan.extract`.
- [x] 1.3 Verify with unit specs that the dump stages calculate nothing if the debug output is off.
- [x] 1.4 Find the target of a binding through the chosen producers in `ValidateOptionConsumptionStage`. Verify with unit specs for a target in the plan, a target in a null-safe mapping, and a target that is not in the plan. Verify with a compile test the scenario "A rival operation for the same target has no effect" of `directive-options`.
- [x] 1.5 Give each value its type and nullness when it is created, and remove `setTyping` and the `Optional` fields (design D6). Verify with the unit specs of the graph.
- [x] 1.6 Build the identifiers of values, operations and scopes one time. Verify with a unit spec that `id()` returns the same object for each call.

## 2. Declared targets and steps

- [x] 2.1 Add the difference between a declared target and a step to `TargetLocation` (design D4). Verify with unit specs for equality and for the text of the segment.
- [x] 2.2 Create a step for a port of a conversion that has no source yet, and a declared target in each other case. Verify with unit specs for each row of the table in design D4.
- [x] 2.3 Let `TargetNames.declaredTarget` read the location, and remove the search through the consumers. Verify with its unit spec.
- [x] 2.4 Verify with a unit spec that uses two assemblies for the same name that the order of the expansion has no effect on the declared target (scenario "A step is not the declared target" of `graph-model`).

## 3. The element edge

- [x] 3.1 Add the element edge to `Dep`, and accept it only from a scope to its direct parent (design D2). Verify with unit specs for a valid edge, a port edge that crosses a boundary, an edge in the wrong direction, and an edge that skips a level.
- [x] 3.2 Connect the result in a child scope to its operation with this edge, and add the query for this result. Remove the child scope from `Operation`. Verify with unit specs that the result is not a port source.
- [x] 3.3 Let the calculation of the cost, the plan, the diagnostics, the hoisting, the code generation and the check for options use the query. Verify with their unit specs, and with a unit spec for the cost of an operation with an element edge.

## 4. A scope is one element at one position

- [x] 4.1 Give `ChildScope` the identity of design D1, and remove its operation and its result. Let the graph create exactly one object for each identity. Verify with unit specs for the same position, a different target, a different element type, a different nullness, a nested scope, and a null-safe mapping. **Stop and ask if design D1 does not hold.**
- [x] 4.2 Let `TargetNames`, the self-call rule and `ValidateMethodCyclesStage` use the parent and the target of the scope. Verify with their unit specs, and with a unit spec for a method cycle in which two operations use one scope.
- [x] 4.3 Verify with a unit spec that two chosen operations that use one scope render two correct lambdas, each with its own variable.
- [x] 4.4 Verify with compile tests that two targets with the same element type keep their own names in errors, and their own answer of the self-call rule (scenarios of "Operations on the same element share its scope" in `graph-expansion`).
- [x] 4.5 Verify with a unit spec or a compile test that three nested lists need less than three times the operations of two nested lists. Verify that the test fails without task 4.1.

## 5. The view of a scope

- [x] 5.1 Use `scopeView` in `GraphDumpWriter` in place of the copy of vertices and edges, and remove `valuesIn` (design D3). Verify with unit specs that the view is live, that it contains no element edge, and that the text of a dump does not depend on the insertion order.
- [x] 5.2 Correct the Purpose paragraphs of the main specs `graph-model` and `container-expansion` where they name the rule that no edge crosses a scope, because a delta cannot change them. Correct the comments in the code that name this rule or an owner of a scope. Verify with a search in `openspec/specs` and `processor/src/main`.

## 6. Full verification

- [x] 6.1 Verify that no integration test is changed, with `git diff --stat` against the start of this change. New tests are permitted.
- [x] 6.2 Repeat the measurement of design.md and record the numbers there. Stop and ask if three nested lists need more than 500 operations.
- [ ] 6.3 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.4 Commit with `/commit-commands:commit`, signed off, as `refactor`.

## Workflow follow-up

- After the archive, correct two scenario titles in the main specs, because a delta cannot rename them: "Child scope nests its owning Operation" in `graph-model`, and "Edge is partitioned to its from-node scope" in `graph-debug-output`.
