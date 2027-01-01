# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on is commit `04997385`.

`CallableMethodFilter.filter` collects the methods that percolate can call. `withoutRepetition` keeps one declaration of each method per receiver. Then `CallParameters.of` describes the parameters of the kept declaration, with a `TypeUse` that contains the marks. The result is a map with the `ResolvedMethod` as its key.

Two facts cause the defects:

- `CallParameters` sees only the kept declaration, so the marks of the other ones are lost.
- The equality of `ResolvedMethod` uses only the element. Two containers that inherit one generic method thus have one entry, with the types of the first container.

```mermaid
flowchart LR
    D[Callable declarations] --> W[withoutRepetition:<br/>one per method and receiver]
    W --> K[Kept candidate]
    D -- "all declarations of<br/>the same method (new)" --> P[CallParameters.of]
    K --> P
    P -- "one entry per candidate (new)" --> I[IndexCallableMethods]
```

This change is no shift in the architecture.

## Goals / Non-Goals

**Goals:**

- The names of the supertypes do not decide what a called method gets.
- A strategy still gets a complete `CallParameter` and reads no annotation.

**Non-Goals:**

- No rule for the result of a called method. Its type is not a part of `MethodCandidate`: `MethodCallBridge` reads it through `ResolveCtx.typeUse`. A rule for it needs a change of the SPI, and the spec `callable-method-discovery` excludes such a field today.
- No rule for different names of the parameters or for `@Ambient` in only one declaration. These select the argument, and no value of them satisfies both declarations.

## Decisions

### D1: A mark counts only if all declarations have it

A method with an unmarked parameter can change its argument. Percolate creates the converted argument for this one call, so nobody else changes it. A new list without a wrapper thus satisfies both declarations: it can be changed by the method, and no other code changes it.

*Alternative: an error, as for two supertypes of a mapper.* There, percolate writes the method, and no result satisfies both callers. Here, the argument without a wrapper satisfies both. The author of the mapper often cannot change a used type either. Rejected.

*Alternative: the mark wins if one declaration has it.* The method then fails at run time if it changes its argument. Rejected.

### D2: The rule for one place

| Declarations at one place | The mark of the parameter |
|---|---|
| all `MODIFIABLE` | `MODIFIABLE` |
| at least one `MODIFIABLE` | `MODIFIABLE` |
| all `UNMODIFIABLE` or `VIEW`, also mixed | the mark of the kept declaration |

`UNMODIFIABLE` and `VIEW` have the same effect at a target, so it has no meaning which one is taken. The parameters of two declarations of one method have the same types, so their parts have the same positions. The nullness comes from the kept declaration, as today, because this declaration satisfies all.

### D3: `CallParameters.of` gets all declarations

`CallableMethodFilter` gives `CallParameters.of` the kept method and all callable declarations with the same receiver for which `SharedSignatures.isSame` is true. If no declaration satisfies all, each one stays a candidate, and each one gets the same marks.

The same type can be written with fewer parts in one declaration: javac says that `List<?>` and `List<? extends Object>`
are the same type, and an unbounded wildcard has no parts. A part that a declaration does not write has no mark.

`CallParameters` combines the marks, because it is the one place that describes a parameter for a strategy. It reads the other declarations with the recording resolver too, because their annotations now change the result.

*Alternative: combine the marks in `SharedSignatures.satisfyingAll`.* This method selects a declaration and has no value for a type that no declaration has. Rejected.

### D4: One entry per candidate

The key of the map becomes the `CandidateDescriptor`, which contains the receiver. `IndexCallableMethods` asks for the parameters of a candidate and not of a method. `isOnlyByName` stays a question about the method, because its answer depends only on the annotations of the element.

*Alternative: put the types into the equality of `ResolvedMethod`.* `TypeMirror` has no useful equality. Rejected.

### D5: The tests run a used class, and compare the code of two interfaces

A used class cannot inherit two method bodies from two interfaces, and `MapperRunner` creates a mapper only without
constructor arguments. The compile tests thus run the method with a used class, or a mapper class, that inherits the
method from a class and an interface. For two interfaces of a used type, they compare the generated code.

## Risks / Trade-offs

- [A method whose declaration has the mark in only one of two interfaces now gets a list without a wrapper] → This occurs today for one of the two orders of the names. The list is new, so the promise of the mark is not broken.
- [An argument that already has the type of the parameter is passed as it is, with and without a mark] → As today, and the manual says it: percolate does not copy the argument of a conversion method.
- [The readers still see only the kept declaration, for the names and `@Ambient`] → Non-goal, see above.
