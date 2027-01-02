# Design

## Context

See `proposal.md` for the reasons. This design depends on the change `agree-parameter-marks-of-called-methods`: after it, `CallableMethodFilter` gives `CallParameters` all declarations of a method, and each candidate has its own parameters.

Two places read a name of a parameter of a called method:

- `ArgumentRefusals`, for a call that selects its arguments by name.
- `CallRules.unnamedKey`, for an ambient key that is the name of the parameter.

Both ask `ParameterNames.unknown(method)` if the class file contains the names. Names that are not known never connect two methods. This is the rule that different names need too, but `ParameterNames` sees only one element.

```mermaid
flowchart TD
    D[All declarations of one method] --> K{Equal keys and<br/>equal OnlyByName?}
    K -- no --> E[Error at discovery]
    K -- yes --> N{Names in the class file,<br/>and equal in all declarations?}
    N -- no --> U["candidate with the reason in unnamed"]
    N -- yes --> C[candidate]
    U -- call by name --> R[Refusal with the reason]
    U -- each other call --> G[Call]
    C --> G
```

The change adds one field to a class of the SPI. It is no shift in the architecture: the engine describes a method, and a strategy reads no annotation.

## Goals / Non-Goals

**Goals:**

- The names of the super-types do not decide which value a parameter gets.

**Non-Goals:**

- No comparison of names where they have no effect. Two interfaces often use different names for one parameter.

## Decisions

### D1: Different annotations are an error at discovery

The kept declaration decides if a strategy offers a call at all. For example, `box(String s, Integer k)` without `@Ambient` has two mapped parameters, so no strategy offers it for a `String`. An error at the call would thus occur for only one order of the names. So percolate compares the declarations when it collects the methods.

The comparison is: the key of each parameter by its position, and `isOnlyByName`. This is what `CallParameters` reads already. The names are not a part of it, because D2 has the rule for them.

*Alternative: `@Ambient` counts if one declaration has it.* Two different keys then still contradict each other. And a method with one parameter is a conversion in one declaration and has no source in the other one. Rejected.

*Alternative: `@Ambient` counts only if all have it.* A declared ambient parameter then has no effect, and there is no message. Rejected.

The text is `'box(java.lang.String,java.lang.Integer)' is declared by two supertypes of m.Service with different mapping declarations. Declare the method in m.Service`. It agrees with the text for the abstract methods of a mapper.

For the methods of the mapper itself, `DiscoverAbstractMethodsStage` reports a group of abstract methods already. So the new check leaves out such a group and reports only a group with at least one method that has a body. The rule for abstract methods stays stricter: it also compares the names if a declaration says something to percolate, because `source` uses the names.

The comparison has its own class, `CalledDeclarations`, which `DiscoverCallableMethodsStage` calls before the filter. The filter stays a function from the descriptors to the view. The error is per method and per inheriting type, so two used types with the same two super-types give two errors. `MapperContext.containerOf` gives the inheriting type of a receiver.

### D2: Different names refuse only a call by name

The reason goes into the new field `MethodCandidate.unnamed`, together with the reason for a class file without names. `CallParameters` creates both, so `ArgumentRefusals` reads one value and does not ask `ParameterNames`. `CallRules.unnamedKey` still asks `ParameterNames`. The field does not say which of the two reasons it has, and different names must not refuse an ambient key that the author wrote. Such a key can be equal to the name in the kept declaration, while a different parameter has different names. `Input.unnamed` is the same concept for the parameters of the mapper method.

The text is `the parameters of 'box(java.lang.String,java.lang.String)' have different names in m.I1 and m.I2. Declare the method in m.Service`. Only the parameters without a key count, because a parameter with a key does not get its value by its name. If one of the declarations comes from a class file without names, that reason has priority: its names are not known, so a comparison has no meaning.

*Alternative: a table in `MapperContext` that only the engine reads.* `NamedCalls` and `ExpandStage` create `CallRules` with a `ResolveCtx` only, so the table needs a second way through the engine for one fact about a candidate. Rejected.

*Alternative: keep each declaration as a candidate of its own, so that two calls are ambiguous.* A call with a source would then be ambiguous too, although the names have no effect there. Rejected.

### D3: The error for a method that no mapping calls

The error of D1 occurs also if no mapping calls the method. It needs an annotation of percolate in at least one declaration, so the types are written for percolate, and the mapper has the same rule for its own methods.

## Risks / Trade-offs

- [One interface is compiled without `-parameters`, and both have `@Ambient Integer order`] → Its key is then `arg1`, so the error of D1 occurs although the source texts are equal. Before, the name of the interface decided if the call got its value. The solution is the same, or a key in `@Ambient("order")`.
- [The author cannot change the used type, because it comes from a library] → They write an interface that extends it and declares the method, and put this interface into `uses`. The manual says it.
- [A strategy of a third party creates a `MethodCandidate`, for example in a test] → The constructor gets one more argument. The migration page names it. 2.0.0 is not released.
- [A strategy of a third party uses the names of a candidate with a reason in `unnamed`] → The engine refuses a premise `Premise.input` of such a call, independent of the strategy.
