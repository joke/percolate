# Design

**Warning: this change shifts the architecture.** It replaces the decision "only cost decides" (2026-12-23) for the structure of a mapping. The author decided this on 2026-12-25.

## Context

- `conversion-goals` gives goals `S => T` with rules of all strategies.
- `REVIEW-2.0.0/prototype-2-structure.patch` tested a similar order of cases. It removed 17 defects without a special rule for any of them, and the graph for five nested lists became 24 nodes in place of 3,338. It is not complete: 62 of 633 integration tests failed, and it crashed in some cases.
- This design is stricter than the prototype. It has no comparison of the depth of nesting. **This version was not built.** The behaviour matrix is the first check of it.

## Goals / Non-Goals

**Goals:**
- A developer can predict a mapping from the two types and the own methods.
- One meaning for each pair of types, at each place.

**Non-Goals:**
- An option for automatic flattening. A method is sufficient.
- `Collection`, `Iterable` and `Queue` as a source for a `List`, wildcards, and conversions between arrays of primitives. They fit into the rule and can follow after 2.0.0.
- Tables with two types, such as `Map<K, V>` with a conversion.

## Decisions

### D1. The cases

The first case that applies is taken. If it has no solution, the goal has no solution.

```mermaid
flowchart TD
    S["S => T"] --> C0{declared children?}
    C0 -->|yes| B[build T from the children]
    C0 -->|no| C1{same type?}
    C1 -->|yes| U[use the value, or copy a container]
    C1 -->|no| C2{own method for exactly this pair?}
    C2 -->|yes| M[call it]
    C2 -->|no| C3{can S be absent?}
    C3 -->|yes| A[convert the present value; T accepts absence, or a default applies]
    C3 -->|no| C4{is T a supertype?}
    C4 -->|yes| U2[use the value, or copy a container]
    C4 -->|no| C5{does an own method fit as in Java?}
    C5 -->|yes| M2[call the most specific one]
    C5 -->|no| C6{are both sequences?}
    C6 -->|yes| E[map each element: ask again for the elements]
    C6 -->|no| C7{is T a container?}
    C7 -->|yes| W[convert the value and wrap it]
    C7 -->|no| C8{is S a sequence?}
    C8 -->|yes| X[refused]
    C8 -->|no| K[the cheapest chain of conversions]
```

"Same type" and "exactly" include the nullness at each depth. "Container" is a sequence or a presence type (`Optional`, `Mono`). A value that can be absent is a `@Nullable` value or a presence type.

Two methods for exactly the same pair are an ambiguity, also if percolate generates one of them. Today the cost hides this in some places: a `@Nullable` method selects the default method, and a list method with the same methods reports the ambiguity.

### D2. No depth

The review proposed to flatten if the source is nested deeper, and to wrap if the target is nested deeper. With that rule, `List<List<A>>` to `List<C>` gives `[C1, C2, C3]`, and `[C1, C2]` after a method `C first(List<A>)` is added. We measured this with the prototype. The recursion of case 6 has no such change: without the method the mapping is refused, and with the method it calls the method for each inner list.

### D3. Strategies state a kind, and one unit selects

A rule states its kind: use, copy, call, present, each, wrap, convert, build. One unit of the engine, `Structure`, keeps the rules of the first case that applies. Strategies stay local: none of them knows the order or another strategy. The solver still compares costs only.

The question from 2026-12-23 was if the engine can know nullness. The answer of this design: `Structure` asks the type seam if a source can be absent, because absence is a fact of the type. The solver does not know it. Alternative: the strategy for absence states that it "takes the goal over". Rejected: this is the rule that `takesOverBinding` had in the old engine, and no reader found it.

### D4. Calls of generated methods

The author writes the body of a `default` method. Percolate writes the body of an abstract one, so only calls of abstract methods can form a cycle.

An abstract method is a candidate only in the cases 2 and 5, and in case 5 only by subtypes, never by boxing or widening of a primitive. An abstract method is never a step of a chain in case 9. A goal then only becomes smaller (an element, a present value) or more general, so two methods cannot call each other with the complete source. We concluded this and did not prove it. The check for a cycle thus stays as a protection.

A separate algorithm that selects over all methods, as the review proposed, is then not necessary.

### D5. Defaults

`target = default(convert(source))`: the present value takes the same route with and without a default. The literal is a value of the target type. If the target type has no literal, the text is a separate goal from `String` to the target type, with the options of the binding. A default of `01.01.20` with the format `dd.MM.yy` thus gives a `LocalDate`, and a method of the author can create a type of its own.

The fact "below a default" in the key of a goal (`conversion-goals`, D2) is then not necessary.

### D6. Two kinds of container

| Kind | Data | Examples |
|---|---|---|
| sequence | open, close, copy, the intermediate type, if it accepts `null` elements | `List`, `Set`, arrays, `Stream`, `Flux` |
| presence | wrap, value or `null`, map | `Optional`, `Mono` |

The engine has one built-in strategy for each case, and the containers are data for it. `Optional` thus has no special position. The kind is explicit: a presence type can never be opened as a sequence and lose empty elements. `SourceProjection` is replaced by "open".

### D7. Flux and Mono

- `Flux<A>` to `Mono<List<B>>` has two readings: "wrap a list" (this blocks) and "collect". A module can state a direct rule of the kind "each" for a sequence into a presence of a sequence. The `reactor` module does this with `collectList`, so no blocking route is asked.
- `Flux<T>` to `Mono<T>` with `single()` disappears because of case 8: it fails at run time for zero or two elements. The same applies to `Flux<T>` to `T` in `reactor-blocking`.
- `Mono<A>` to `Flux<B>` is refused, as `Optional<A>` to `List<B>`: an empty sequence does not stand for an absent value. A method with `mono.flux()` solves it. An exception for reactive types would be a special case.
- `Mono<T>` to `T` in `reactor-blocking` is case 3: the module declares how a `Mono` gives its value.

## Risks / Trade-offs

- [The cases are not complete] → Certainty: medium. The matrix has rows for each pair of kinds. If a row has no clear case, stop and ask.
- [More mappers are refused] → The error says which method is missing. The migration page has one row for each change.
- [`[[A1, A2]]` becomes `[[A1], [A2]]` without an error] → The migration page names it first. It is the only silent change to a valid result, together with a `defaultValue` that no longer changes a present value.
- [A null handler for a list, `List<X> orEmpty(@Nullable List<X>)`, is not a step before the elements any more] → The author returns the target type from this method, or makes the target `@Nullable`.
- [A method for equal types has no effect until `add-using-method`] → Both changes ship in 2.0.0.
