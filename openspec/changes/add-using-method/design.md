# Design

## Context

See proposal.md for the motivation. A cost cannot express "always this method": a direct assignment costs nothing, and each call costs more. A prototype with the design below gave correct code for equal types, conversions before and after the call, defaults, and the selection between two equal methods. It refused a valid recursion, and its errors were not helpful.

## Goals / Non-Goals

**Goals:**
- An explicit choice that uses the existing concepts of the engine.

**Non-Goals:**
- `@Named` or a different qualifier. A method name is sufficient.
- `using` for each element of a container.
- A way to exclude a method from the automatic selection.
- An assembly from more than one source.

## Decisions

### D1: The call is an assembly with one argument

A constructor call takes its values from child targets. The named call does the same with exactly one child, the argument. The declared source belongs to the argument, not to the target:

```mermaid
flowchart LR
  S["source p.name"] --> A["argument of upper"] --> O["call upper"] --> T["target name"]
  S -. "not available" .-> T
```

A target without its own source reads no source (`graph-expansion`, "A demand draws only on its declared supply"). Thus each other route has nothing to read, and the named method wins without a cost or a special rule. The engine does not learn about `using`.

Alternatives: a constraint for the target (the design from July). Rejected: it also refuses the conversions before and after the call. A very low weight. Rejected: `using` is not a preference.

### D2: The reader writes two bindings

`MapDirectiveReader` binds the target without a source and with the input `using`. It binds the argument as a child of the target, with the source and with the inputs `defaultValue`, `format` and `zone`. The name of the child is not a valid Java identifier, so no constructor, builder or setter can match it. The reader also rejects the conflicts, because the rules for the shape of `@Map` belong to it.

### D3: One new strategy offers the call

The strategy reads the input `using`, queries `CallableMethods.named`, and offers one call for each method with one mapped parameter. It marks the input as consumed. It supplies `@Ambient` parameters in the same way as `MethodCallBridge`; both use one shared collaborator.

If no method has the name, or no method has the correct number of parameters, it offers a refusal at the `using` value.

### D4: A nullable source uses a second offer

The null-safe mapping from `make-nullness-explicit` needs a source at the target, but the source is at the argument now. For a `NULLABLE` target and a `NON_NULL` parameter, the strategy therefore also offers a call that skips `null`, with a `NULLABLE` argument. It has a higher weight, so the direct call wins when the source cannot be `null`. The prototype did not cover this, so task 1.3 proves it.

### D5: Recursion looks at the argument

`SelfCallConstraint` and `ValidateMethodCyclesStage` read the source of the target today, and there is none. For a sub-target port they must read the declared source of the child. This also corrects the text of errors: the location of the argument is shown as the target.

### D6: The query by name is a part of the SPI

`named(String)` is an abstract method, like `producing`. Alternative: filter the result of `producing`. Rejected: it does not find a method whose result needs a conversion, and it cannot separate an unknown name from an incorrect type.

## Differences after element-nullness

This plan is older than `make-nullness-explicit` and `element-nullness`. The items come from a comparison of the plan with the code, not from a prototype. Update the tasks before the implementation starts.

- **The child for the argument exists.** `Port.ARGUMENT` and `Port.argument(TypeUse)` are a part of the SPI, and `NullnessCrossing` uses them for a `defaultValue`. D1 and D2 use this child and add no second one.
- **A list argument would be copied.** Percolate now copies each container for a target, and the argument of `using` is a demand like a target. `fullNames(p)` would become `fullNames(new ArrayList<>(p))`. This breaks "It SHALL NOT copy the argument or the result of a method" (`container-expansion`). A strategy cannot see that a demand is the argument of a method, because the argument of a `defaultValue` must still be copied. **This is an open decision**, and task 1.5 must test it.
- **Two overloads can be equal.** `MethodCallBridge` prefers the more specific parameter by looking at `ProduceDemand.source()`. The target of a `using` has no source, so this rule does not apply. A subtype costs one step for each supertype, so `text(Number)` and `text(Object)` are ambiguous for an `Integer`. The scenario "Overloads" must state the expected result.
- **An argument of a general type.** `using = "text"` with `text(Object)` and a list gets the list only with the high weight of `Widening`. The named method still wins, because no other route exists.
- **The second offer of D4** has a `TypeUse` for the argument. Only its outer nullness becomes `NULLABLE`; the type arguments stay equal. An element with a different nullness is mapped before the call.
- **One path can have several source values.** The engine asks for each of them at the argument, so `using` needs no change.

## Risks / Trade-offs

- [A list method that is written for one binding is also selected automatically for other bindings with the same list types] → The manual states this. If two list methods exist, the ambiguity error shows it.
- [A renamed method breaks the binding] → This is a compile error at the `using` value.
- [The deepest miss can hide the refusal for incorrect types behind a generic message] → Task 3.2 tests the text for each error.

## Migration Plan

No migration is necessary for mappers. Implementors of `CallableMethods` add `named(String)`. Do not continue the branch from July; its decisions about names and conflicts are included here.
