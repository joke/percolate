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
    C1 -->|no| C2{own method for this pair?}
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

"Same type" and "exactly" include the nullness at each depth. A method for a pair takes exactly the source type and returns exactly the target type. For a `@Nullable` target, a method with exactly this parameter whose result is only different because it is never `null` is also a method for the pair; a method with the exact result wins over it, and two methods of the same rank are an ambiguity. This does not apply if source and target without `@Nullable` are the same type, so a method for equal types never replaces the use or the copy. "Container" is a sequence or a presence type (`Optional`, `Mono`). A value that can be absent is a `@Nullable` value or a presence type.

Two methods for exactly the same pair are an ambiguity, also if percolate generates one of them. Today the cost hides this in some places: a `@Nullable` method selects the default method, and a list method with the same methods reports the ambiguity.

### D2. No depth

The review proposed to flatten if the source is nested deeper, and to wrap if the target is nested deeper. With that rule, `List<List<A>>` to `List<C>` gives `[C1, C2, C3]`, and `[C1, C2]` after a method `C first(List<A>)` is added. We measured this with the prototype. The recursion of case 6 has no such change: without the method the mapping is refused, and with the method it calls the method for each inner list.

### D3. Strategies state a kind, and one unit selects

A rule states its kind: use, copy, call, present, each, wrap, convert, build. One unit of the engine, `Structure`, keeps the rules of the first case that applies. Strategies stay local: none of them knows the order or another strategy. The solver still compares costs only.

The question from 2026-12-23 was if the engine can know nullness. The answer of this design: `Structure` asks the type seam if a source can be absent, because absence is a fact of the type. The solver does not know it. Alternative: the strategy for absence states that it "takes the goal over". Rejected: this is the rule that `takesOverBinding` had in the old engine, and no reader found it.

### D4. Calls of generated methods

The author writes the body of a `default` method. Percolate writes the body of an abstract one, so only calls of abstract methods can form a cycle.

An abstract method is a candidate only in the cases 2 and 5, and in case 5 only by subtypes, never by boxing or widening of a primitive. An abstract method is never a step of a chain in case 9.

These restrictions do not exclude a cycle: `@Nullable C f(A a)` and `@Nullable C g(@Nullable A a)` call each other (`g` passes the present value to `f`, and `f` fits `g`). The check for a cycle is thus necessary, and it is sufficient:

1. Each goal keeps the method that it belongs to (the caller), unless its source is a part of the source of the parent: an element of a sequence, or the value of a read. No other goal drops it.
2. A call in a goal with a caller is either refused (the method itself, or an abstract method with the same types) or an edge in the graph of the check, which refuses each cycle.
3. A call in a goal without a caller passes a part of the input of the method. A recursion without an end would need infinitely many such calls, each with a smaller part of one value. A finite value without a cycle of references has no such chain.

The argument assumes that an accessor gives a part of its object. An accessor of the author that makes a new, larger value, or data with a cycle of references, can still recurse.

A separate algorithm that selects over all methods, as the review proposed, is not necessary.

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

## Decisions made during the implementation

Each decision follows rule A of D1. None of them adds a case or changes the order.

| Topic | Decision |
|---|---|
| Presence forms | `present` handles the value of a `@Nullable` or a presence source. A presence inside a presence is flattened if the elements of the target are no presence type. `@Nullable Optional<A>` for `Mono<Optional<A>>` keeps the `Optional` as the value of the `Mono`. |
| Primitives | Boxing `int` to `Integer` is a conversion. A primitive value also feeds each supertype of its wrapper (case 4), so `int` for `Number` compiles now. |
| Arrays | An array with a different component is no supertype case. It is mapped element by element (case 6). One array is one element of a wrapper. |
| Null that stays null | A `@Nullable` source for a `@Nullable` supertype is used directly. |
| Equal types | A method for equal types never replaces the use or the copy. |
| Facts of a goal | `element` and "below a default" are gone. A goal states if it is a step of a chain, and if it is a step that reads a text (D5, case 9). An element goal has no caller. |
| Depth ceiling | The ceiling is a part of the equality of a key, so the creation order cannot change an error. |
| Engine rule "a conversion is not used if it ignores a source with the target type" | Removed. Case 0 decides first. |
| Text default | The text of a `defaultValue` is converted inside `orElseGet` or `requireNonNullElseGet`, so it is computed only if the value is absent. |
| Flux target | `reactor-blocking` offers no rule for a `Flux` target. |
| Processor path | `reactor` names `Flux` and `Mono` by name, so the processor path needs no `reactor-core`. |
| A method that accepts `null`, for a `@Nullable` target | Decided by the author on 2026-12-26: `T conv(@Nullable S)` is a method for the pair of `@Nullable S` and `@Nullable T` (case 2), so it is called with `null`. Before this decision `null` stayed `null`, and the method was ignored without an error. `T conv(S)` does not accept `null`, so `null` stays `null`. |
| The same rule for other sources | It applies to each source type: for `Optional<A>` into `@Nullable C`, `C conv(Optional<A>)` is called also for an empty `Optional`. A `@Nullable` method beside a non-null method with the same parameter calls it, with the options of that method, for example its default. |
| A method that accepts `null`, beside a default | The argument of a default is no `@Nullable` target of the author: a method with a non-null result is not called with an absent value, because the default would have no effect. The goal states that it feeds a default (`GoalKey.defaulted`). |
| A method that accepts `null`, for a container target | With a target such as `Optional<C>` or a non-null `List<C>`, case 2 does not apply to `C conv(@Nullable A)`: an `Optional` stays empty for `null`, and a `List` is refused. |
| Equal types that can be `null` | A `@Nullable` list or array of equal types is copied if it is present. No method is called, also not for its present value. |
| Content of a wrapper in a lambda | The compiler gives no expected type to it, so a value of a subtype is cast to the element type of the target. |
| SPI that lost its last caller | `ResolveCtx.isIterable` and `ResolveCtx.typeArgumentCount` are removed. |
| Passing values on | The test "the body only reads its variable" is inside the named constructor `ScopeCodegen.passingOn`, because each element mapping and each presence mapping uses it. |
| The units of the selection | `Structure` takes the order of the cases. `DeclaredCase` (case 0 and a goal without a source), `ChainCase` (case 9), `MethodFit` (cases 2 and 5), `TypeShapes` and `Offers` answer its questions. |

### Consequences for errors

- A built-in mapping cannot reach the depth ceiling any more. Only a strategy of a third party can.
- A cycle of methods comes from calls that pass the complete input: declared members that take it, or a present value that goes back to a method for the same type without `@Nullable`.
- "percolate cannot map these sequences element by element" is a fallback, so the reason of a strategy wins.

Two methods for one present value can differ with and without a default: `conv(@Nullable A)` is the method for the pair of `@Nullable A`, but the present value below a default is an `A`, for which `c(A)` wins.

## The integration tests that changed (task 5.1)

There is no gap: each change has the same meaning or follows rule A.

| Spec | Change | Class |
|---|---|---|
| `SubtypeSpec` | Arrays are mapped element by element. `int` for `Number` and `List` for `Object` are case 4. | same meaning; announced |
| `DeclaredDefaultSpec` | The default applies after the conversion. A list of nullable elements uses `singletonList`. | announced |
| `ElementNullnessSpec`, `NullContradictionSpec`, `ElementContradictionSpec` | The message names a method signature. No flattening, no null handler before the elements, no nullable value for a sequence. A `Mono` in a `Mono` is flattened as an `Optional` in an `Optional`. | announced |
| `CopiedSourceSpec` | A method for equal types is not called. `List<String>[]` copies each inner list. | announced |
| `OneValueToStreamSpec` | A nullable value for a `Stream` is refused. An array of arrays is mapped element by element. | announced |
| `SelectionByCostSpec` | The types decide: each element gets its own list. | announced |
| `SelfCallSpec`, `SharedElementScopeSpec`, `SearchEndsSpec`, `ReactorSelfCallSpec` | No chain and no wrapping through a container. A sequence never becomes one value. | announced |
| `NonNullContentSpec` of `strategies-builtin` and `reactor`, `NullSafeMappingSpec` | Simpler code, or "the return value" for the content of a `Mono`. | same meaning |
| `AmbientDiagnosticsNegativeSpec`, `UsedTypeSpec` | New words for a missing ambient value. | same meaning |
| `MigrationDocExampleSpec` | `OrderMapper` has no method `same` any more. | announced |
| `NullableElementSpec` | A nullable value for a `Flux` is refused, also with a method that accepts `null`. A `Mono` result of an element conversion is not flattened into a `Flux`. | announced |
| `ReactorContainerEndToEndSpec` | `Mono` for `Flux` and `Flux` for `Mono` of one value are refused (D7). | announced |
| `ReactorBlockingEndToEndSpec`, `ReactorBlockingDocExampleSpec` | A `Mono` for a non-null value and a `Flux` for one value are refused (D7). The example maps to an `Optional`. | announced |

## The size of the graph (task 5.3)

All methods of a mapper, `*.full.dot`, measured with the sources of `conversion-goals` task 4.3.

| Mapper | Rules before | Rules now | Goals before | Goals now |
|---|---|---|---|---|
| `TeamMapper` (3 methods) | 152 | 25 | 80 | 25 |
| `TeamMapper`, nullable default | 658 | 33 | 289 | 33 |
| five nested lists | 471 | 6 | 186 | 6 |
| five nested lists, nullable default | 2,530 | 11 | 950 | 11 |
| 60 properties | 90 | 85 | 80 | 76 |
