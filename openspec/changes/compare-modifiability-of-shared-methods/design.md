# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on is commit `b9de3254`.

`DiscoverAbstractMethodsStage.declarationOf` takes one of the declarations of a method. It compares what the readers found, and then it asks `SharedSignatures.satisfyingAll` for the declaration that fits all. `satisfies` looks at the type, the nullness and the checked exceptions. No step looks at the `Modifiability` of a `TypeUse`, and `satisfyingAll` takes the first fitting declaration by the name of its type.

```mermaid
flowchart TD
    D[Declarations of one method] --> R{Equal mapping<br/>declarations?}
    R -- no --> E1[Error: different mapping declarations]
    R -- yes --> M{"Equal marks?<br/>(new)"}
    M -- no --> E2[Error: different marks]
    M -- yes --> S{One satisfies all?}
    S -- no --> E3[Error: different nullness<br/>or checked exceptions]
    S -- yes --> T[Take it]
```

`satisfyingAll` has a second caller, `CallableMethodFilter`, for the methods that percolate can call.

This change is no shift in the architecture.

## Goals / Non-Goals

**Goals:**

- The names of the supertypes do not decide if a result can be changed.

**Non-Goals:**

- No comparison for the methods that percolate calls (D3).
- No knowledge in the engine about which types a strategy can wrap (D2).

## Decisions

### D1: An error, and no stricter declaration that wins

A caller of `I1` expects a list that refuses each change. A caller of `I2` can expect a list that they can change. Neither result satisfies both. For a parameter, the mark is a promise of the caller that the value never changes, and a caller of the other interface did not make it. So percolate refuses the two declarations, as it does for other differences.

*Alternative: the unmodifiable result wins.* A caller of the other interface then gets an `UnsupportedOperationException` at run time. Rejected.

*Alternative: no error, because "a mark never causes an error" is a rule of `collection-modifiability`.* The reason for this rule is that a mark on one type must not stop a mapping. Here two declarations contradict each other, and percolate cannot know which one the author wants. The rule gets one exception.

### D2: Each different mark is a difference

`SharedSignatures` gets a method `haveEqualMarks(declarations)`. It writes the marks of each declaration as a text and compares the texts, as `haveEqualDirectives` does. The text contains only the parts that are not `MODIFIABLE`, each with its position: the result or the index of the parameter, and then the indexes of the type arguments. The uses come from the methods `result` and `parameter`, which exist, so a mark of the type argument of a generic supertype counts.

| First | Second | Comparison |
|---|---|---|
| `@Unmodifiable List<A>` | `List<A>` | different |
| `@Unmodifiable List<A>` | `@Immutable List<A>` | equal |
| `@Unmodifiable List<A>` | `@UnmodifiableView List<A>` | different: the two have a different effect on a source |
| `@Modifiable List<A>` | `List<A>` | equal |
| `List<@Unmodifiable List<A>>` | `List<List<A>>` | different |
| `Collection<A>` | `ArrayList<A>`, no marks | equal, because only marks are in the text |

A mark without an effect, for example at a bean or at an `ArrayList`, counts too. Only the strategies know which types get a wrapper, and the engine must not know it.

*Alternative: compare `TypeUse.modifiabilities()`.* This list has one entry for each part. Two result types with a different number of type arguments then are different without any mark. Rejected.

*Alternative: put the marks into the text of `directives`.* This text contains the names of the parameters if it is not empty. Two declarations with equal marks and different names of the parameters would then be a conflict. Rejected.

### D3: Not for the methods that percolate calls

The comparison is in `declarationOf`, and not in `satisfies`. In `satisfies`, it would also apply to a used type that inherits one method from two interfaces. Both declarations would then be candidates, and the call would be ambiguous. This contradicts the rule that a mark selects no method. A mark at the result, or at a part of the result, of such a method gave the same code for both orders of the names in each test.

A mark at a parameter can change the code. This is so where percolate converts the argument: a method that `using` names, or a method with several parameters. For example, a used type inherits `Box box(List<String> titles)` from two interfaces, only one of them marks the parameter as `@Unmodifiable`, and a `Set<String>` feeds it. One order of the names passes `Collections.unmodifiableList(...)` to the method, and the other order passes an `ArrayList`. The mark of a part of a parameter has the same effect on each element. The result of the mapper is the same, but the method can get a list that refuses a change. This change does not alter this behaviour. It is an open point.

### D4: The text of the error

`'map(java.util.List<java.lang.String>)' is declared by two supertypes with different marks for modifiability, such as @Unmodifiable. Declare the method in the mapper`

If the mapping declarations are different too, the author gets only that error first. One method thus has one error, as today.

### D5: The tests are in a new spec

The compile tests are in `SharedModifiabilityMatrixSpec`, beside `InheritedMethodMatrixSpec`. They need their own annotation types and the text of the error.

### D6: The requirement about one method names the new error

The requirement "One method from two super-types is one method" of `mapper-discovery` says which declaration percolate implements. The change modifies it too, so that it does not contradict the new requirement after the sync.

## Risks / Trade-offs

- [A mapper that compiles today gets an error, also if the mark has no effect, for example at a bean] → It needs the same method in two supertypes with different marks. The error gives the solution. The migration page names it.
- [The JDK 17 and JDK 21 compilers hide the annotations on the types of a compiled class. If one interface is compiled and the other one is a source, two equal marks look different] → The solution of the error is the same. Before, the name of the interface decided here too. The manual describes the hidden annotations already.
- [Two result types can have their type arguments in a different order, so equal marks can have different positions] → Very rare. The result is an error and no wrong code, and the solution is the same.
- [A wildcard is a part of its own in the position, so `List<? extends @Unmodifiable List<A>>` and `List<@Unmodifiable List<A>>` have different positions for one mark] → Only possible for two result types that differ in a wildcard. The result is an error and no wrong code, and the solution is the same.
- [A mark at a parameter of a method of a used type can decide if the argument gets a wrapper, and the name of the interface then decides (D3)] → As before this change. Open point.
