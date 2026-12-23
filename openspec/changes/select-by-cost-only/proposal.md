# Proposal

## Why

The model of percolate is simple: each strategy offers its options with a cost, and the lowest cost wins. Some code does not obey this model. If two conversion methods are equal, percolate silently uses the method that is declared first, so a new order of the methods changes the generated code. Other decisions are made before the cost is known, and the author cannot see them. In addition, the calculation of the cost can miss a plan if two values can produce each other.

## What Changes

- **BREAKING**: two equal routes for a value are a compile error that names both routes. Today the first one wins.
- **BREAKING** (SPI): `ExpansionStrategy.priority()` is removed. A strategy states a preference only with a weight.
- Methods of used types with the same signature as an own method are no longer hidden. At equal cost the mapper itself wins, then the order of `uses`, as today.
- A used method can now win if the own method does not satisfy the target, for example because it returns `@Nullable`.
- An abstract mapper method still gets its own body. Percolate never replaces it with a call of an equal used method.
- A declared `defaultValue` applies in each case. Today, in code without null marking, a default together with a conversion is a compile error.
- The cheapest plan does not depend on the order in which the graph is read.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `plan-extraction`: equal costs are an ambiguity, the cost has one more component, and cycles give a correct result.
- `default-values`: a declared default is a part of each route.
- `expansion-strategy-spi`: `priority()` is removed.
- `graph-expansion`: the identity of an operation, and the rule for abstract methods.
- `callable-method-discovery`: the index contains equal methods.
- `used-mappers`: precedence is a part of the cost.
- `realisation-validation`: the ambiguity error.
- `processor`: the order of the strategies.
- `user-manual`: the selection rules and the migration.

## Impact

- `spi`: `ExpansionStrategy`.
- `processor`: `Cost`, `ExtractedPlan`, `SpecDeduplicator`, `CallableMethodFilter`, `GoalSpec` and one validation stage.
- `strategies-builtin`: `NullnessCrossing` loses its priority and its duplicate offers. `MapDirectiveReader` binds a default in a different way. Some weights of containers and builders change.
- Users: a mapper with two equal conversion methods must remove one of them, or name one with `using` after `add-using-method`.
- This change depends on `associate-by-name`, which decides the source before the cost. `make-nullness-explicit` and `expand-lazily` depend on this change.
