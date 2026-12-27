# Design

## Context

See `proposal.md` for the reason and `specs/collection-modifiability` for the behaviour. These facts of the present code shape the design:

- `TypeUse` is the only description of a type in the SPI. Its equality uses its text, which has the name and the nullness of each part.
- `GoalKey` contains the source and the target as a `TypeUse`. Two equal keys are one goal with one plan.
- `Structure` uses the equality of source and target for its case 1.
- `JspecifyNullabilityResolver` reads each type at its declaration. It knows the places where an annotation can describe a value: the type as written, the member, and the type argument of a type variable.
- `Sequence.close` gets the target. `Sequence.wrap` gets only the element, and `Sequence.copy` gets only the code of the source.
- `ContainerCopies` copies `Collection` and `Map`, which are no sequences.
- `ExpressionTypes.isCopy` finds a copy that needs a cast, because Java gives `new ArrayList<>(x)` its own type without a target type.
- `Sequence` and `TypeUse` were added after 1.3.2, so no release contains them.

This change starts from the code after `add-map-conversion`.

Certainty: the generated forms (D4) were compiled with `javac --release 11 -Xlint:all -Werror` and run outside of percolate. The rest was read in the code and not prototyped. Certainty is high for D1, D4 and D6, and medium-high for D2, D3 and D5.

## Goals / Non-Goals

**Goals:**
- The mark has an effect only on the code of a new collection and on the question if a copy is necessary.
- A container decides itself how it becomes unmodifiable. The engine has no syntax for it.

**Non-Goals:**
- A check of the marks, as for nullness. The author of this project decided this: developers know their collections.
- A dependency on a library with such annotations, or a list of their packages.

## Architecture

**There is no shift in the architecture, but the description of a type grows.** `TypeUse` gets a third fact beside the type and its nullness. In contrast to the nullness, this fact is not a part of the equality, and no relation between two types reads it.

```mermaid
flowchart LR
  A["annotation at the type<br/>or at the member"] --> R["reader of a type"]
  R --> T["TypeUse with a mark<br/>for each part"]
  T --> K["GoalKey<br/>separate goals"]
  T --> S["case 1: use, copy,<br/>or map each element"]
  T --> C["container<br/>wrap or not"]
  T -. "ignored" .-> F["fits, equality,<br/>selection of a method"]
```

When percolate copies, wraps or passes on, for equal types:

```mermaid
flowchart TD
  P{"marks of the parts<br/>agree?"} -->|no| E["map each element or entry"]
  P -->|yes| U{"target marked as<br/>unmodifiable?"}
  U -->|no| M["copy"]
  U -->|yes| V{"source unmodifiable<br/>and no view?"}
  V -->|yes| O["pass on"]
  V -->|no| W["copy and wrap"]
```

## Decisions

### D1. The mark is a property of `TypeUse`

An enum with the values `MODIFIABLE`, `UNMODIFIABLE` and `VIEW`. The present constructor and the factories give `MODIFIABLE`. `withNullness` must keep the mark. Each place that makes a `TypeUse` from another one must carry it: `Supertypes`, `MemberReader`, and the parts of a captured type.

Equality and `toString` stay as they are, so `Structure`, `ChainCase`, `RuleAdmission` and `PresentValue` ignore the mark without a change.

Alternative: the mark as a part of the equality, as the nullness. Rejected: a method for `List<A>` would then be no exact method for an `@Unmodifiable List<A>`, and the mark would select methods.

Alternative: an option of the binding, as `format`. Rejected: an element has no options, so an inner list could not have a mark.

### D2. The key of a goal has the marks

`GoalKey` gets one more part of its equality: the marks of the source and the target, at each depth. Without it, `List<A>` to `List<C>` and `List<A>` to `@Unmodifiable List<C>` are one goal, and one of the two targets gets the wrong collection. The marks at each depth are necessary, because the goal for the elements belongs to the goal around it.

A mapper without marks has the same number of goals as before.

### D3. Equal types with different marks

For equal types, the strategy that copies decides at the top: use, copy, or copy and wrap. The offers of the kinds `USE` and `COPY` stay exclusive, so there is no ambiguity.

If the marks of the parts do not agree, case 1 and case 4 prefer an `EACH` offer, if one exists. A type without such an offer, for example a class with a type argument, keeps its present offer. This is the behaviour that a different nullness of a part already has, but it never refuses.

Two marks agree if both are `MODIFIABLE`, or if the source is `UNMODIFIABLE` and the target is not `MODIFIABLE`. One method of `TypeUse` or of the seam answers this for the engine and for the strategies.

Alternative: the parts are always passed on. Rejected: a `List<@Unmodifiable List<A>>` would contain lists that can be changed, and nothing would say it.

### D4. The generated forms

| Case | Form |
|---|---|
| elements to a `List` | `.<List<B>>collect(ArrayList::new, List::add, List::addAll)` |
| elements to a `Set` | `.<Set<B>>collect(LinkedHashSet::new, Set::add, Set::addAll)` |
| one value | `new ArrayList<>(Collections.singletonList(value))`, and `LinkedHashSet` with `singleton` |
| one value, unmodifiable | `Collections.<B>singletonList(value)`, which already refuses a change |
| unmodifiable | `Collections.<B>unmodifiableList(...)` around the form without the mark |

- `Collectors.toList()` and `toSet()` do not promise that the result can be changed.
- `Collectors.toCollection(ArrayList::new)` does not compile at each place. In a list in an `Optional`, `javac` finds an `Optional<ArrayList<String>>`. As the argument of `unmodifiableSet`, it finds no type. The form with a type argument compiles at both places. `add-map-conversion` uses the same form for a map.
- The type argument is the target with each wildcard replaced by its bound. Both strategies must use one helper for it.
- `List.copyOf` and `Set.copyOf` are not possible: they refuse `null`, and `Set.copyOf` has no order.
- A result with a type argument has the declared type, and a cast around it is a warning of `-Xlint:cast`. `ExpressionTypes` must thus not add a cast to a wrapped copy. It must add one to one value in a modifiable list, as it does for a copy.
- `singletonList` also takes `null` and an array, so the special cases for both in `CollectionContainer.wrap` are not necessary any more.

### D5. The container wraps

`Sequence.wrap` gets the target in place of the element, and `Sequence.copy` gets the target too. `close` has it already. `CollectionContainer` wraps in one place for the three operations. `ContainerCopies` does it for `Collection` and `Map`, and `MapMapping` for the map interfaces that have a wrapper in `Collections`. The wrapper for a `SequencedMap` exists only from Java 21, as the type itself.

`CollectList` and `BlockingFlux` have a short form for a `List`, which does not call `close`. They must use it only for a target without a mark, or map the list to its wrapper. Reactor gives an `ArrayList` there, but its documentation does not promise it. A test fixes this.

Alternative: the engine wraps after each step. Rejected: it would need to know the container, and a list inside of a `Mono` is made in the middle of a step.

### D6. Only the simple name counts

The reader compares the simple name of the annotation class with a fixed list. It uses the places that `JspecifyNullabilityResolver` uses for the nullness, in the same order, but not the marks of a class or a package.

The author of this project decided this. Many libraries have such annotations, and none is as frequent as JSpecify. `Immutable` is on the list because the libraries for concurrency and Error Prone use this name. Most of these are permitted only at a class, so they rarely stand at a member. An annotation at the class `C` itself says nothing about a `List<C>`.

A class of its own reads the marks, and the resolver of a type uses it, so that a type is still read at one place.

## Risks / Trade-offs

- [The generated code of almost each mapper with a collection changes, and many specs compare its text] → The first group of tasks changes only the form for a target without a mark. It lands as a commit of its own, and the behaviour matrix must stay the same.
- [A type already has `@Immutable` or `@Unmodifiable`, and code changes the result] → This code then throws `UnsupportedOperationException`. The annotation said it before. The migration page names it.
- [An annotation of the same name has a different meaning] → Accepted with the decision for D6. A method for the pair is the way out.
- [An unmodifiable source is marked, but its owner changes it] → The mark is a promise of the author. `@UnmodifiableView` is the name for the other case.
- [The JDK hides the annotation of a compiled class] → The result can then be changed. Percolate does not report it, because a mark never causes an error. The manual says it. An annotation at the member is not hidden.
- [An unmodifiable list with elements that can be changed] → The wrapper is not deep. The manual says it.
- [Two copies for one `List<A>` that feeds a marked and an unmarked target] → They are two different results.

## Migration Plan

No mapper must change. An own `Sequence` changes the parameters of `wrap` and `copy`. An author who wants to change a result removes the annotation from the target.

## Corrections during the implementation

These points differ from the text above, or the text above does not say them.

- `Collection` is no sequence. A `Collection` target has thus no element conversion and no single wrapped value. The behaviour matrix runs `Collection` with a copy only, from a `Collection` and from a `List`. A `Map` has no single wrapped value.
- A sequence is never wrapped into another sequence. An array or `null` as the one value of a list comes only from a method of the author.
- The helper for the bound of a wildcard is the class `Wildcards`. The helper for the wrappers of `Collections` is the class `Unmodifiables`.
- `ContainerCopies.copyCode` gets the target. It gets the target of the goal also if it copies by the type of the source. That target can be a type such as `Object`, which has no wrapper.
- `SortedMap`, `NavigableMap` and `SequencedMap` are not copied without a mark. A source of such a type is passed on to a target without a mark, as before. For a target that is marked as unmodifiable, and that has the type of the copy, percolate copies into a `TreeMap` or a `LinkedHashMap` and wraps the result. Without this copy, the specified result was not possible for equal types.
- A mark can stand at a part that percolate cannot wrap. Such a part can lead to a mapping of each element. If the mapping of an element only reads the element, `ScopeCodegen.passingOn` writes no call of `map`. No change was necessary for this.
- A value that can be absent is not mapped by element in case 1 and case 4. Its present value is mapped, and the parts then follow their marks.
- `ValueWrapping` gives the complete target to `Sequence.wrap`.
- The generated examples of the manual are not files of the repository. `compileTestJava` makes them. No example had to be changed by hand.
- The new class `ModifiabilityReader` reads the marks. `NullabilityResolver` got the method `annotatedModifiability`, because `Supertypes` reads an annotation of a type variable.
- A copy of a `SortedMap` whose key type is a wildcard, for a target that is marked as unmodifiable, has the natural order of the keys and not the comparator of the source. Java selects the constructor `TreeMap(Map)` there. This was read in the Java rules and not tested.

## Corrections after the verification

The verification found these defects. They are corrected, and each one has a test. Where a point above says something different, this section applies.

- A value that can be absent did not give its parts their marks. `Optional<List<A>>` to `Optional<@Unmodifiable List<A>>` gave the source, and a `@Nullable` list or a nullable element lost the marks of the target. Case 1 now takes the `PRESENT` offer for such a value, and `PresentValue` takes the content type from the target for equal types.
- A mark at a part that is an array caused a `clone` of each element. A mark at a part that is a class without type arguments caused a mapping of each element. `TypeUse.partsAgree` now ignores the mark of such a part, because no code can wrap it. This needs no list of containers: it asks the language only. A sequence of a third party has a type argument or is an interface, so it can react, also as a part. A generic class or an interface without a wrapper as a part, such as `ArrayList<A>`, still causes a mapping of each element.
- `partsAgree` compared the parts of a wildcard by their position. The part of a wildcard is now its bound.
- Two arrays that were both marked were passed on. A source is now passed on only for a target type that percolate wraps.
- An unmodifiable `SortedMap`, `NavigableMap` or `SequencedMap` was passed on to a target without a mark. It is now copied. Without a mark, it is passed on as before.
- The copy of a sorted map with a wildcard key, for a marked target, did not compile. This corrects the point above about the comparator, which was wrong. The wrapper now names no type arguments for such a key. The copy compiles and keeps the comparator.

Limits that stay:

- A sequence whose argument is a wildcard has no mapping of its elements, with or without a mark. A mark at its bound thus has no effect, for example in `List<? extends @Unmodifiable List<A>>` as the target.
- A part of a `Collection`, of an `Iterable` or of a class with type arguments has no mapping of its own, so its mark has no effect.
