# Proposal

**Order: 2 of 8 on the branch `structure-by-type`, after `behaviour-matrix`.** This change replaces the engine and the strategy SPI. It keeps the behaviour, except for the cases in "What Changes".

## Why

The engine asks "what can produce a value of type `T` at this place". Since `associate-by-name`, each target has at most one declared source, so the question can be "how does `S` become `T`". The present question needs locations, scopes, type variables, two landing passes and source projections only to connect a place with its source again, and it is asked again at each place. With 60 properties, percolate creates 1,060 operations, and only 119 of them are different.

A prototype of the new question passed 630 of 633 integration tests without a change of a spec. It gave byte-identical code for 2,415 random mappers, and it needed about half of the engine code.

## What Changes

- The engine solves goals `S => T`. Equal goals are solved one time for the complete mapper.
- **BREAKING** (SPI): a strategy answers for one goal and gets its source and its target. Type variables, port selectors, child scope specifications and constraints disappear.
- **BREAKING** (SPI): a negative weight is an error that names the strategy.
- A target with declared children never uses its source as a complete value. `@Map` lines for a mapping between equal types have an effect now.
- Two strategies with the same label and cost are an ambiguity now. Today the class name decides without a message.
- A search that does not end becomes a compile error that names the strategy.
- The debug output shows goals and rules. The third view (`transforms`) is removed.
- The specifications that describe the classes of the old engine are retired.

Each other difference in behaviour is a defect of this change. The new structure rule follows in `structure-by-type`.

## Capabilities

### New Capabilities

- `conversion-goals`: what a goal is, which sources it can use, when two goals are the same, which calls are permitted, and that the search ends.

### Modified Capabilities

- `graph-expansion`, `graph-model`, `polymorphic-conversion`, `demand-constraints`: retired. `conversion-goals` contains the behaviour that stays.
- `plan-extraction`: the selection works on goals and rules.
- `expansion-strategy-spi`: the new questions and answers of a strategy.
- `strategy-refusals`: a refusal belongs to a goal and a strategy.
- `realisation-validation`: the search for the reason of an error follows goals.
- `container-expansion`: requirements about type variables and scopes disappear.
- `directive-reading`: the sink has no constraint.
- `expansion-test-harness`, `engine-test-quality`: how the new engine is tested.
- `graph-debug-output`: two views of goals.
- `nullability`: the identity of a value becomes the identity of a goal.
- `builtin-strategy-unit-tests`, `source-path-resolution`, `type-conversion`, `enum-conversion`: requirements that name operations, scopes or type variables.
- `user-manual`: the pages for authors of strategies.

## Impact

- `processor`: the packages for the graph, the expansion, the validation of a plan, the code generation for a plan, and the dump.
- `spi`: the strategy interface and its value types.
- `strategies-builtin`, `reactor`, `reactor-blocking`: each strategy is ported. The code snippets do not change.
- The unit specs of the replaced classes are written new. This is the largest part of the work.
- Mapper authors: no change is necessary, except for a mapper that depended on an ignored `@Map`.
