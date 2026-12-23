# Proposal

## Why

Percolate sometimes selects the source of a return value by its type. The author did not write this association, and it can be wrong without a message. For `String text(UUID id, @Ambient String prefix)`, the generated method returns `prefix`, also if the mapper has a conversion from `UUID` to `String`. Release 2.0.0 is already a breaking release, so this is the time for one clear rule: a name connects a source to a target, and a type only selects the conversion.

## What Changes

- A method with exactly one parameter without `@Ambient` uses this parameter as the implicit source of the return value. This is the behavior of today for such methods.
- **BREAKING**: an `@Ambient` parameter is never an implicit source. It is a source only if a `@Map` names it, or if a method asks for it with its own `@Ambient` parameter.
- **BREAKING**: a method with two or more parameters without `@Ambient` has no implicit source. Today the first parameter with a matching type wins. The author must name the source.
- `target` in `@Map` is optional. Without it, the directive describes the return value: `@Map(source = "ids")`. The form `target = ""` stays valid.
- If the source of a return value is missing, the error says so and shows the solution. Today the message names an internal intermediate type or an endless call.

Bean properties do not change: each property needs a `@Map`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `graph-expansion`: the implicit source, and no selection of an input by type.
- `ambient-parameters`: an ambient parameter is a source only by name.
- `mapping-discovery`: a directive without a target.
- `realisation-validation`: the error for a missing source, the text of the self-call error, and the refusal of a demand for its intermediates.
- `strategy-refusals`: the refusal of a demand for its intermediates.
- `user-manual`: the rule, and the migration.

## Impact

- `annotations`: `Map.target()` gets a default.
- `processor`: `SourceCandidates`, `SelfCallConstraint` and the expansion of a return value.
- `strategies-builtin`: `MapDirectiveReader`.
- Users: only methods with an `@Ambient` parameter or with two or more mapped parameters, and without a named source for the return value. In a prototype, all example mappers and all integration tests of this repository passed without a change.
- `select-by-cost-only` depends on this change.
