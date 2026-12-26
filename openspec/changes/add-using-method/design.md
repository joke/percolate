# Design

This design replaces the one from before `conversion-goals`. That one used a child target for the argument, a second offer to skip `null`, and two changes of the rules for recursion. None of them is necessary now.

## Context

- The binding tree has one node for each target property and its supply (`binding-tree`).
- The types of a source and a target decide the structure (`mapping-structure`). A named method is a decision of the author, so it comes before all cases.
- The design was not prototyped. Certainty: medium-high.

## Goals / Non-Goals

**Goals:**
- An explicit choice that uses the existing concepts.

**Non-Goals:**
- `@Named` or a different qualifier. A method name is sufficient.
- `using` for each element of a container.
- A way to exclude a method from the automatic selection.
- An assembly from more than one source.

## Decisions

### D1. A named method divides one mapping into two

```mermaid
flowchart LR
  S["source p.name"] -->|"goal: source => parameter, with default, format and zone"| A[argument]
  A --> M["upper(...)"]
  M -->|"goal: result => target"| T["target name"]
```

Both parts are ordinary goals. The first one has the options of the binding, the second one has none. No route goes around the method, because no goal from the source to the target exists. The cost has no effect.

Alternatives: a very low weight for the named method. Rejected: `using` is not a preference. A constraint for the target. Rejected: it also refuses the conversions before and after the call, and constraints do not exist any more.

### D2. The candidate

The candidates are all methods with the name and with exactly one parameter without `@Ambient`. If there is more than one, the rules of `mapping-structure` for own methods select: the exact parameter type, then the most specific one that fits as in Java. If none fits directly, the first goal must convert the source. Then exactly one candidate can have a solution, or the mapping is an ambiguity.

### D3. Absence

If the source can be absent and the parameter does not accept it, the case for absence applies to the complete mapping: the present value goes through both parts, and an absent value gives an absent target or an error. If the parameter accepts `null`, the method is called for `null`. A `defaultValue` replaces an absent source before the call.

This differs from a mapping without `using`, where the default applies after the conversion. The reason: the author names the method for each value of the binding, and the default is written at the source of this method.

### D4. Containers

The argument and the result of a method are not copied (`container-expansion`, "A value without a change of its container is passed on"). The first goal thus gives a list to the method itself. This closes the open decision of the earlier design.

### D5. Recursion

The first goal reads the source path of the binding. The rule for a self-call already asks if this source is the complete parameter. A cycle of named methods with complete parameters is found by the check for cycles.

### D6. The query by name

`named(String)` is an abstract method of `CallableMethods`, like `producing`. Alternative: filter the result of `producing`. Rejected: it does not find a method whose result needs a conversion, and it cannot separate an unknown name from an incorrect type.

### D7. Errors

The binding tree resolves the name of the method before the search, as each other name. An unknown name gets a proposal with a similar name. Only "the types do not fit" comes from the search. The text names the method, its parameter type and its return type.

## Risks / Trade-offs

- [A list method that is written for one binding is also selected automatically for other bindings with the same list types] → The manual states this. For equal types it cannot happen.
- [A renamed method breaks the binding] → This is a compile error at the declaration.
- [The place of the default differs with and without `using`] → The manual shows both.

## Corrections after the earlier changes

The plan was written before the changes `conversion-goals`, `structure-by-type`, `binding-tree`, `accessible-members`,
`reactor-correctness` and `remaining-fixes`. These points differ from the plan.

- D1: the engine divides the mapping in `GoalSearch`, not in the binding tree. The binding holds only the name. A rule
  of the named method gets an argument goal (the binding without the name, with its default, format and zone) and, only
  if the result is not already assignable to the target, a result goal. A result is thus not copied.
- D2: `MethodCallBridge` offers the methods of `named(...)`, and `NamedCase` selects. The number of mapped parameters is
  checked by the strategy, because the processor reads no annotation. The error is thus a refusal of the search and
  not an error of the binding tree (this changes D7 for this one case).
- D2: "two equal candidates" follows the automatic selection: the mapper wins over a used type, and `uses` in order.
  Two candidates with unrelated, equally specific parameter types are an ambiguity. If no candidate accepts the source
  directly, each one is offered, and more than one with a plan is an ambiguity independent of cost
  (`ValidateAmbiguityStage`, with `CostSettler.reached`).
- D3: an absent source goes to each candidate whose parameter can be absent (`@Nullable` or a presence type). Else the
  case for a present value applies. With a default, the selection reads the source of the argument.
- D5: only a call of the method itself with its complete source is refused. Two abstract methods with the same types can
  name each other; each cycle is found by the check for cycles. The result goal keeps the caller, so a conversion of the
  result cannot call the method on its complete parameter.
- D7: the reader rejects `using` without a source, with a constant and empty. The nested target is rejected by the check
  of the targets. The other texts come from `NamedMethodCheck` (unknown, unusable), the strategy (parameter count), and
  `RealisationDiagnosticsStage` (types do not fit: the text names each method with its parameter and result type).

## Further decisions

- A goal with a name has no options, so no strategy checks a format or a default against the complete mapping.
- The type of an overloaded setter is chosen from the result types of the named methods: those that take the source
  directly, else all.
- The ambiguity error proposes `using` only if the method names tell the routes apart and the target is not an element.
- SPI additions beyond the proposal: `Goal.using()` (default method) and `DirectiveSink.using(...)` (abstract, so it
  breaks an implementor of `DirectiveSink`). `CallableMethods.named(...)` is abstract, as planned.

## Changes of behaviour that the proposal does not name

- The text of the ambiguity error for two equal routes can now contain "name one of the methods with using in @Map".
- An implementor of `DirectiveSink` must add `using(...)`.

## Changes of existing tests

| spec | change | class |
|---|---|---|
| `SelectionByCostSpec` | the expected hint of the ambiguity error names `using`, except for an element | announced (task 2.3) |
| `StructureSpec`, `SearchCasesSpec` | a mock `NamedCase` in the constructor | same meaning |
| `ExpandStageSpec` | a mock `SourcePathCheck` in the constructor | same meaning |
| `ResolveNamesStageSpec` | a mock `NamedMethodCheck` in the constructor | same meaning |
| `GoalSearchSpec`, `SearchCasesSpec` | a `NamedGoals` in the constructor; `GoalSearchSpec` also declares the new question `admission.isNamedCall` | same meaning |
| `DiscoverCallableMethodsStageSpec` | declares the new call `filter.names` | same meaning |
| `PlanBuilderSpec` | `step` gets the type of its result | same meaning |
| `PropertyTypesSpec` | `undecided` gets the optional name | same meaning |
| `FakeResolveCtx` (spi) | implements `named` | same meaning |

## Corrections after the verification

- D2: `NamedCase` separates the two phases of Java. A method that takes the source as a subtype, or that widens a
  primitive value, hides one that needs boxing or unboxing. Before, `f(long)` and `f(Object)` were an ambiguity for an
  `int`, although a mapping without `using` calls `f(long)`.
- D3: the content of an absent source is nullable for a named method if the target takes a null content (`@Nullable`, or
  a presence type whose `map` accepts `null`, as `Optional`). A result that is `null` or an `Optional` then feeds an
  `Optional` target. A mapping without `using` is not changed.
- D3: a source that can only be read by blocking, as a `Mono`, gives no `null` to a parameter that accepts it. The case
  for absence applies: an empty source gives an empty target without a call.
- D3: a `defaultValue` for such a source cannot reach the argument without blocking, so it is a compile error. A mapping
  without `using` allows it, because there the default applies to the target. This limitation stays.
- D5: the result goal keeps the caller. A method that takes the complete source can return it, and a conversion of the
  result that calls the generated method again would then never end, for example `using = "self"` with `Node self(Node n)`.
  A valid method such as `Node next(Node n)` is refused too, because percolate cannot see the difference. A part of the
  source (`source = "n.next"`) or a method with a body that converts the result is the way. An element of a result is a
  part, as an element of a getter result is.
- D7: a goal remembers the named method whose result is its source (`GoalKey.returnedBy`). The error for the refused
  call names `using`, and a result that can be `null` where no `null` can stand is reported as such. Before, both errors
  blamed the source or asked for a method that the author already has. The error for a method with type parameters says
  that percolate does not fill them in.
- Diagnostics: if a target with declared parts misses a part, a refusal about the own source of the target is not
  reported (`RealisationDiagnosticsStage.causes`). Before, a method with one parameter that can be absent reported the
  return value, with three solutions that do not apply to it. This is older than this change and also happens without
  `using`; it is corrected here because it hides the error of a binding with `using`.
