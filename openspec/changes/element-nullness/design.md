# Design

## Context

See proposal.md for the motivation. These facts of the code control the design:

- The engine compares types in three places: `SourceCandidates` (source and port), `Unifier` (template and source) and `ExpandStage` (result and demand). Only the first and the third examine nullness, and only the outermost one.
- `ChildScopeSpec` gives the element of a source the fixed nullness `NON_NULL`.
- `ProduceDemand.elementNullness` reads the mark of the type that declares the mapper method, not the mark of the class that declares the target.
- `SourcePathDescender` lands each accessor of a segment, but continues with only the cheapest one.

The current processor gave these results in a test. There is no prototype of `TypeUse`:

- The first, the seventh and the eighth row of the first table in proposal.md, and the last two rows of the second table. The other rows come from tests of 2026-12-23 and 2026-12-24.
- With `percolate.nullness.default=nullable`, `String` to `List<String>` has two plans with the weight 4000: `Stream.of(s).collect(…)`, which gives `[null]`, and `Optional.ofNullable(s).map(List::of).orElse(null)`, which gives `null`.
- A target array gets the result of `toArray()`, which is an `Object[]`, so an element mapping into an array does not compile.
- A method result and an ambient value are boxed without a conversion today: `return this.a(s)` for an `int a(…)` and an `Integer` target.

Facts about the compiler:

- `Types.directSupertypes` loses the annotations of type arguments (JDK 17, 21, 25).
- `List<List<Integer>>` to `List<List<Number>>` with `.map(i -> i)` in the inner mapping does not compile. It compiles with `.<Number>map(i -> i)` or with a cast (JDK 25).

## Goals / Non-Goals

**Goals:**
- One value describes a type completely, and one relation compares two of them.
- The rules for an element are the rules for a single value. No strategy contains a second set of rules.
- The engine still names no container type.

**Non-Goals:**
- Accessors of a generic type with a replaced type variable. They return the type variable today.
- A deep copy. The elements of a container are passed on.
- A smaller graph. The measurements decide if a later change is necessary.

## Decisions

### D1: `TypeUse` is the only description of a type

**This is a shift in the architecture.** Today a type and its nullness go through the SPI and the graph as a pair, and the nullness of a type argument is lost.

```mermaid
classDiagram
  class TypeUse {
    TypeMirror type
    Nullability nullness
    List~TypeUse~ arguments
  }
  TypeUse "1" --> "*" TypeUse : type arguments, array component or bound of a wildcard
```

`List<@Nullable String>` in null-marked code is `List!⟨String?⟩`. The record contains the type of the compiler, so it is not a second model of the type system: questions about types still go to `ResolveCtx`.

It replaces the pair in `Value`, `InputDecl`, `AddValue`, `ChildScopeDecl`, `Port`, `OperationSpec`, `ChildScopeSpec` and the leaves of `PortType`. `DeclaredSource` is removed: the source of a demand is a `TypeUse`. The two demands give one `TypeUse` for the target and for the parent.

The key of a value uses a text that contains the name of each part and its nullness, and no annotation. Two values with the same meaning thus have the same key, also if one has the annotation and the other one only the mark.

**Alternative:** *a method that gives the nullness of an element on demand* (today). The answer then depends on who asks, which is the cause of the first case in the second table.

### D2: A type is read one time, where it is declared

`ResolveCtx` gets one method that reads a type of the compiler at the element that declares it. `nullnessOf` and `elementNullness` are removed. The resolver uses the same order of rules for each part of the type.

```mermaid
flowchart LR
  P["parameter and return type<br/>of the mapper method"] --> R
  G["accessor of the source class"] --> R
  C["constructor, builder or setter<br/>of the target class"] --> R
  M["parameter and result<br/>of a conversion method"] --> R
  R["one reader"] --> T["TypeUse with all parts"]
  T --> E["graph and strategies:<br/>read nothing, only compare"]
```

The annotation of a method, field or parameter applies only to the outermost part (`nullability`: "An annotation on a member describes its value"). The record of the classes for hidden annotations stays around the reader, so it sees each question.

### D3: A strategy module declares types whose content is never `null`

**This adds a small part to the SPI.** With `percolate.nullness.default=nullable`, the reader treats the `String` of an unmarked `Flux<String>` as nullable. This is not possible: a `Flux`, a `Mono` and an `Optional` cannot contain `null`.

The processor cannot name these types, because `reactor` is a separate module. A new service of the SPI, `NonNullContent`, gives the names of such types. The reader uses it after the annotations and before the marks. An explicit `@Nullable` still has its effect, so the error for `Flux<@Nullable B>` stays.

The user confirmed this rule for `Flux`. It is necessary for `Mono` and `Optional` for the same reason.

**Alternatives:**
- *Read the bound of the type parameter.* `Flux` of Reactor 3.8.6 is `@NullMarked`, so its content is non-null by JSpecify. Rejected: `Optional` and older versions of Reactor have no mark.
- *Let each reactor strategy ignore the nullness.* Rejected: the value `Flux<String?>` stays in the graph and does not fit the results of other strategies.

### D4: One relation decides if a value fits

`ResolveCtx` gets the relation. It has two parts, and both must accept:

| Part | Rule |
|---|---|
| Type | A subtype fits its supertype. A primitive type fits only itself. |
| Nullness, outermost | Only nullable for non-null does not fit. |
| Nullness, type argument and array component | Must be equal, at each depth. |
| Nullness, wildcard | `? extends X` accepts what fits `X`. `? super X` is the reverse. `?` accepts each argument. |

Before the comparison of arguments, the source is described as the demanded supertype: `ArrayList<String?>` as `List<String?>`. Because the compiler loses the annotations here, percolate goes through the declared supertypes and replaces the type variables with the `TypeUse` of the arguments. The type arguments in an `extends` clause are read at the class that contains it.

The result of a method and an ambient value also accept what Java accepts for a primitive type and its wrapper, as today. A source does not need this, because `PrimitiveWrapperConversion` and `WidenPrimitive` convert it and generate a visible conversion.

A raw type has no arguments, so there is nothing to compare.

**Equal nullness of arguments (user, 2026-12-24).** JSpecify has the same rule. The alternative was that `List<String>` fits `List<@Nullable String>`. Both names then mean the same list, and the receiver can add `null` to it. For Java, a `String[]` with a different nullness of its component is the same type, but percolate has no exception for arrays (user, 2026-12-24).

The rule applies to each generic type and not only to containers (user, 2026-12-24). The author writes a method for a type that percolate cannot convert, and percolate uses this method.

### D5: A source container never becomes a target

**User, 2026-12-24:** percolate always copies, as MapStruct does, because one rule without exceptions is easier to understand. An option for a binding can switch the copy off later. The decision of the author is then visible in the mapper.

Today `DirectAssign` offers the source itself for each target. It makes no offer for a `List`, `Set`, `Collection`, `Map` or array any more. A new strategy, `ContainerCopy`, makes the offer for these types:

| Target | Code |
|---|---|
| `List`, `Collection` | `new ArrayList<>(s)` |
| `Set` | `new LinkedHashSet<>(s)` |
| `Map` | `new LinkedHashMap<>(s)` |
| array | `s.clone()` |

```mermaid
flowchart TD
  S["source container"] --> Q{"content is equal,<br/>with its nullness"}
  Q -- yes --> C["ContainerCopy"]
  Q -- no --> E["element mapping (D6)"]
  S --> A["argument of a method:<br/>passed on"]
  M["result of a method"] --> T["target: passed on"]
```

- The port accepts only a source of the same type or a subtype, and only a non-null one. `NullSafeMapping` puts the copy into `Optional.ofNullable(…).map(…)` for a nullable source. In the prototype, a port that also accepted `null` generated a copy that throws.
- The weight is `Weights.COPY`. It is less than a stream with its two steps, and more than a call of a method. A method of the author from `List<A>` to `List<A>` thus replaces the copy.
- `MethodCallBridge` binds the source to the argument directly. The rule is only about the target, so nothing changes there.
- The two strategies use one helper that knows the copied types, so each target has exactly one of the two offers.

A prototype with these rules ran all integration tests of `strategies-builtin` and `reactor`. One of the 351 tests of `strategies-builtin` failed. It compares the text of the generated code for a passed list, so the new text is correct. An earlier version of the prototype also passed the tests of `reactor-blocking`.

**Alternatives:**
- *Remove the direct assignment, and let the stream make the copy.* It needs no new strategy. The test showed that a `List<? extends Number>` and an `int[]` then have no route, that a copy of a `String[]` does not compile, and that a `Set` loses its order.
- *A deep copy.* Rejected: the elements of a `List<Person>` are also not copied.
- *A hook in `Container`.* A container of another author could then be copied too. Rejected until one needs it: such a container is passed on, as today.

### D5a: A step between streams with a different nullness

`List<String>` to `List<@Nullable String>` needs a step from `Stream<String>` to `Stream<@Nullable String>`. For Java these are the same type, and a stream is used only one time, so no code is necessary.

`StreamMap` offers this step for a stream with nullable elements. It has the weight `2 * TIE_BREAK`, because with one `TIE_BREAK` it has the same cost as the `Stream.of` of D8. It renders its input:

```mermaid
flowchart LR
  L["List⟨String!⟩"] -->|stream| S["Stream⟨String!⟩"] -->|no code| N["Stream⟨String?⟩"] -->|collect| T["List⟨String?⟩"]
  M["method with the result List⟨String!⟩"] --> L
```

It is a demand for a concrete type. Thus it also works if the list is the result of a method, where no source exists for a type variable. The result is the code that `List<String>` to `Set<@Nullable String>` has today: `s.stream().collect(…)`.

`Container.collect` gets the target type, because an array needs it: `Arrays.stream(s).toArray(String[]::new)`. This also corrects each element mapping into an array of objects.

**Alternative:** *the element mapping `map(x -> x)`*. It needs no new step, but it generates a useless call, and it does not work for the result of a method.

### D6: The null-safe mapping also handles elements

The child scope of an element takes the nullness of the matched source. All rules for a single value then apply without a change: `NullSafeMapping` offers its operation for a nullable target, `NullnessCrossing` reports a contradiction, and a method that accepts `null` costs less.

```mermaid
flowchart TD
  E["element A? of the source"] --> Q{"element of the target"}
  Q -- "B?" --> N["Optional.ofNullable(a).map(conv).orElse(null)"]
  Q -- "B?, conv accepts null" --> D["conv(a)"]
  Q -- "B!" --> X["compile error"]
```

The scope of the null-safe mapping is a child of the scope of the element. This nesting exists today for lists in lists. `NullSafeMapping` gives its element the name of the source, so the element hides it and stays the only source.

Two texts change:

- The error for an element does not name `defaultValue`, because a default applies only to a binding. It names a `@Nullable` element and a method that accepts `null`.
- If a source and a target differ only in the nullness of a type argument, `NullnessCrossing` records a refusal that names both types and proposes a method. Without it, the error for a `Map` is the generic one.

### D7: An element never becomes an empty stream

`StreamOf` and `JustOrEmpty` make no empty stream and no empty `Mono` for an element of a container. `ProduceDemand.isElement()` tells them that the demand is for an element. The engine already knows it, because the text of an error needs it (D6).

Without this rule, `Stream.ofNullable` leaves out a `null` element, because it is offered for each nullable source. The user confirmed the error. With `percolate.nullness.default=nullable`, a list of lists without null marking thus does not flatten. A method of the author that accepts a `null` list and gives a stream still works.

**Changed during the implementation.** The plan was a bound for the type variable of `flatMap` that refuses a nullable match. A test showed that this is not sufficient: `List<List<@Nullable String>>` to `List<List<String>>` compiled, and each element became its own inner list, because the map of the outer list used `Stream.ofNullable` for an inner element. The rule of `isElement()` prevents both cases, so the bound is not necessary.

### D8: `null` gives `null` for one value and a list

In the case of Context, the list with one `null` element and the `null` list have the same weight. The rule "null passes through a conversion to a nullable target" makes the second one correct. `Stream.of` for a nullable element thus weighs one `TIE_BREAK` more, and `Stream.ofNullable` two.

For a target that is not nullable, `List<@Nullable String> m(@Nullable String s)` gives a list with one `null` element, as today.

### D9: A subtype is a source for each kind of match

- **Port with a concrete type**: the relation of D4.
- **Port with a type variable**: `Unifier` describes the source as the type of the template first. `Stream<A>` matches a class that implements `Stream`.
- **Projection of a container**: `Container` describes the source as its own kind first. `ArrayList<A>` gives `Stream<A>`, and the `iterate` operation then accepts the source by the relation.

An element of a subtype can now be used without a conversion. In a nested mapping, the compiler does not find the type of `list.stream().map(i -> i)`. The engine thus generates a cast for the result of a lambda if its type is a subtype: `map(i -> (Number) i)`.

**Changed during the implementation.** The plan was a type argument, `.<Number>map(i -> i)`, in `StreamMap`. The compile tests showed that `Optional`, `Mono`, `Flux`, the result of a method and a copy need the same. One cast in `BuildMethodBodies` covers all of them, and no strategy must know the problem. A second cast is necessary for an array, because `Arrays.stream(integers)` gives a `Stream<Integer>`: `Arrays.stream((Number[]) s)`.

**The weight of a subtype.** `Object` accepts each source, also a container. Without a weight, percolate would select routes that no author wants. `Widening` in the SPI has the rules, and each strategy that uses its source directly asks it:

| Use of a source as its supertype | Weight |
|---|---|
| `Integer` as `Number` | one `STEP`, so a method `Number conv(Integer i)` wins |
| `List<Integer>` as the one element of a `List<List<Number>>` | more than each mapping that keeps the structure |
| `List<String>` as the one element of a `List<Object>` | no offer: the author means a list with the same elements |
| `List<String>` as the argument of `f(Object)` | more than each mapping of the elements, so a list target calls `f` for each element |
| `List<String>` as an `Object` or an `Iterable<String>` target | no offer: the source would become the target (D5), and percolate knows no copy for this target |

`Integer[]` for `Number[]` gets no clone. The clone is an `Integer[]`, and it throws if a `Double` is put into it. The element mapping makes a new `Number[]`.

### D10: The more specific method wins

`MethodCallBridge` counts, for each method, how many other methods accept the source and have a parameter that is a real subtype of its own parameter. Each of them adds one `TIE_BREAK`.

| Methods for a `String` | Additional weight |
|---|---|
| `x(CharSequence)`, `y(Object)` | 0, 1 |
| `x(CharSequence)`, `y(Comparable<String>)` | 0, 0: an ambiguity, as in Java |

The strategy reads only its demand and the list of methods.

**Alternative:** *the length of the path to the supertype*, as the proposal of 2026-12-23 said. Rejected: two unrelated parameters can have paths of a different length, and percolate would then select one of them without a reason.

### D11: One path can have several source values

**This is a shift in the architecture.** Today a binding has at most one source value. After this change, a path has one source value for each different `TypeUse` of its accessors.

```mermaid
flowchart LR
  P["source.x"] --> G["getX(): String"] --> V1["value String"] --> C["conversion"] --> T["target int"]
  P --> F["field x: int"] --> V2["value int"] --> T
```

The descent continues from each value of the previous segment. The engine asks the strategies one time for each source value, so a strategy still sees exactly one source. Operations that do not read the source are equal for each question, and the graph already returns the first one for an equal operation.

An operation that takes over the binding (`graph-expansion`) must exclude the others for all sources of the binding. The engine thus collects these operations for all source values first.

An answer can contain an operation that only a different source feeds, for example `conv(String)` in the question for the `int` field. Its port would get an intermediate value that reads the getter at the same cost, and the two equal routes would be an ambiguity. The engine thus drops an operation from an answer if a different source of the binding feeds one of its ports, and the source of the question does not. The question for the different source gives the operation again.

### D12: A parse with a `format` is total

`TemporalFormat` and `LegacyTemporalFormat` offer the parse with `OperationSpec.of`. Only the blocking reads of `reactor-blocking` stay partial. A prototype of 2026-12-23 passed the integration tests of the built-in strategies.

### D13: The elements of a container wait until it can be opened

An operation that maps an element demands the element only after its source is reachable. The engine first expands all other demands. Then it demands the elements of each operation with a reachable source, and repeats this until there are none.

Without this rule, a nullable container gets its elements two times: directly, and in its null-safe mapping. The direct mapping needs an operation that opens a container that can be `null`. Only a method of the author can do this, so usually no plan can use it. With `percolate.nullness.default=nullable`, this occurs at each level, and the operations double with each nested list.

```mermaid
flowchart TD
  L["List⟨A⟩? of the source"] --> N["null-safe mapping: list is not null"]
  N --> E1["elements"]
  L -.->|"only if a method accepts null"| O["open the list directly"]
  O -.-> E2["elements"]
```

An operation without a reachable source is in no plan. The rule thus changes no generated code. It also needs no costs: the engine only knows if a value can be made, and not which route is the best.

**Alternatives:**

- *`Container.project` gives nothing for a nullable source.* This is one condition, but it is wrong: `List<B> m(@Nullable List<A> s)` with `List<A> orEmpty(@Nullable List<A> s)` then does not compile.
- *The lazy search of `expand-lazily`.* It expands only the cheapest plan. If there is no plan, it must expand everything to explain the error, and the operations double again. With the option, such an error is frequent. It also brings costs into the expansion. The two ideas do not exclude each other.

## Measurements

The mappers of `share-element-scopes`, against the commit before this change (`173a0f55`). JDK 21, new JVM, median of three runs. The operations are the boxes in the `full` debug output. The source of the first three mappers is not in the old change, so they were written again: a list of a class with one property.

Without the option:

| Mapper | Operations, before | Operations, this change | ms, before | ms, this change |
|---|---|---|---|---|
| one list, same nesting in the target | 55 | 55 | 214 | 224 |
| two nested lists, same nesting in the target | 180 | 180 | 246 | 276 |
| three nested lists, same nesting in the target | 381 | 381 | 304 | 305 |
| four nested lists to `Set<String>` | 322 | 322 | 277 | 273 |
| `TeamMapper` | 458 | 458 | 340 | 367 |

With `percolate.nullness.default=nullable`:

| Mapper | Operations, before | Operations, this change | ms, before | ms, this change |
|---|---|---|---|---|
| one list, same nesting in the target | 118 | 174 | 259 | 261 |
| two nested lists, same nesting in the target | 396 | 498 | 293 | 351 |
| three nested lists, same nesting in the target | 842 | 964 | 402 | 452 |
| four nested lists, same nesting in the target | 1456 | 1572 | 488 | 585 |
| five nested lists, same nesting in the target | 2238 | 2322 | 564 | 746 |
| four nested lists to `Set<String>` | 709 | a compile error (D7) | 348 | 339 |
| `TeamMapper` | an ambiguity (D8) | a compile error (D7) | 373 | 527 |

The numbers of the change contain D13. The times before the change for one to five nested lists are from one run.

Without D13, the same five mappers had 238, 1134, 3616, 9790 and 24388 operations, and five nested lists took 4.6 seconds. The first measurement stopped at three levels, so it did not show that the operations double. The limit of the plan, two times the operations with the option, is now met. Without the option, D13 does not change the number of operations.

## Risks / Trade-offs

- [The copy costs time and memory for a large container] → The user accepted it. The later option removes the cost for one binding.
- [The class of a container changes, for example from an immutable list to an `ArrayList`, or from a `TreeSet` to a `LinkedHashSet`. The order of the elements stays] → The migration page names it. A method of the author keeps a special class.
- [`Set` has two forms: the copy keeps the order, but an element mapping uses `Collectors.toSet()`, which does not] → The element mapping does not change here. `Set` promises no order.
- [The copy has the type `ArrayList`, not `List`, so the compiler can fail to find a type in a nested mapping] → Task 3.5 tests nested containers.
- [Each class that compares or creates a type changes, and about 90 unit specifications create a port, a value or a demand] → The first task group introduces `TypeUse` without a change in the behaviour. The integration tests prove it.
- [The step of D5a adds a demand for each stream with nullable elements. With `percolate.nullness.default=nullable`, this is each stream] → A task measures the number of operations with the mappers of `share-element-scopes`, and has a limit.
- [With `percolate.nullness.default=nullable`, a conversion method without a mark can return `null`. It can thus not feed a `Flux` or a `Mono`, and `List<A>` without a mark cannot feed a `Flux`] → This is the meaning of the option. The author puts `@NonNull` or `@NullMarked` on the declaration. The manual states it.
- [A method with a general parameter, such as `String text(Object o)`, now accepts each source, also an `Optional`. It weighs less than one built-in conversion step] → The rule that a method of the author wins is documented. The migration page names this case. For a container, the weight of D9 prefers its elements.
- [A parameter such as `Comparator<@Nullable T>` for a `Comparator<T>` is safe, but it is an error] → The user accepted one rule for all types. A method solves it.
- [The cast of D9 is also generated where the compiler does not need it, for example in a list that is not nested] → It is correct in each position, and one rule is easier to test.
- [A target such as `Object` or `Iterable<A>` for a list is still a compile error] → It was one before this change. A method solves it, and the manual states it.

## Migration Plan

- The commit footer names the removed parts of the SPI and each new compile error.
- The migration page lists each mapping of the first table in proposal.md with its replacement, and the container that is copied now.
- Each task group leaves the check green, so it can be committed and reverted alone.
