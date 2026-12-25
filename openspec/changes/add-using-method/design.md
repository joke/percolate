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
