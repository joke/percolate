# Design

## Context

See `proposal.md` for the reason and `specs/map-conversion` for the behaviour. These facts of the present code shape the design:

- `Structure.elements` (case 6) takes each offer of the kind `EACH`. It asks if the types are sequences only if there is no such offer.
- `Rule.mapping` accepts one content, but a rule can have any number of premises. `PlanBuilder.step` already makes one body for each premise with a scope, and `Locals`, `ExpressionTypes` and `ValidateCheckedExceptionsStage` read all bodies.
- `MethodBody.render` reads only the first body and gives it to a `ScopeCodegen`.
- The variable of a body has a `CodeBlock` as its reference (`Locals.variables`), and not only a name.
- `BranchBody` has the local variables of a body and its value as one expression. Only `BranchCodegen` uses it. It was added after 1.3.2, so no release contains it.
- `Spot` counts how often a goal is asked for an element. `Spot.description` and `RealisationDiagnosticsStage.what` repeat "an element of" with this number.
- `ContainerCopies` already knows `java.util.Map` and copies it to a `LinkedHashMap`.

- `Answer` is a `Rule` or a `Refusal`. A strategy cannot give a warning. `Diagnostic.warning` exists, and `DiagnosticEmitter` reports it to the compiler.
- `ResolveCtx.members` gives the constructors that the generated class can access. `SetterAssembly` finds a constructor without parameters in this way.

Certainty: the generated forms (D3) were compiled with `--release 11` and run outside of percolate, for the classes of the JDK and for an own class. The rest was read in the code and not prototyped. Certainty is high for D1, D3, D4 and D6, and medium-high for D2, D5 and D7.

## Goals / Non-Goals

**Goals:**
- A key and a value are ordinary goals, so nothing new decides how they are converted.
- The engine knows that a step can have a key and a value, but not what a `Map` is.

**Non-Goals:**
- A new kind of `Container`. A map has two contents, and each container has one element.
- A new kind of rule, or a new component of the cost.

## Architecture

**There is no shift in the architecture.** The search starts at the target as before. The strategy stays local: it reads the two types of the goal and asks `ResolveCtx`. The SPI grows by one form of code beside `ScopeCodegen` and `BranchCodegen`, and by a warning that a rule can have (D7).

```mermaid
flowchart TD
  G["goal: Map&lt;K,V&gt; to Map&lt;K2,V2&gt;"] --> R["rule EACH of MapMapping"]
  R --> S["premise: the source"]
  R --> K["premise 'key'"]
  R --> V["premise 'value'"]
  K --> GK["goal: K to K2"]
  V --> GV["goal: V to V2"]
```

How the code of one step is made:

```mermaid
sequenceDiagram
  participant E as engine
  participant C as EntryCodegen of the strategy
  E->>E: select a new name for the entry
  E->>C: key(entry), value(entry)
  C-->>E: entry.getKey(), entry.getValue()
  E->>E: render the plan of the key and of the value
  E->>C: weave(context with source, names, key body, value body)
  C-->>E: the complete expression
```

## Decisions

### D1. One strategy, and no new container

The new strategy `MapMapping` in the package `container` offers one rule of the kind `EACH`. Source and target are read with `ResolveCtx.asSuper` as a `Map`, so a subtype with other type parameters gives the correct key and value. If the class of the target cannot be created (D6), there is no rule, and a refusal says why.

Case 6 then applies without a change of the selection. The cases before it stay first: equal types and supertypes are copied, and a method for the pair is called.

Alternative: `Map` as a `Sequence` of `Map.Entry`. Rejected: an entry is then a value of its own. It would need a rule that makes an entry from an entry, and a `Map` would feed a `List<Map.Entry<K, V>>`, which nobody decided.

Alternative: a third kind of `Container` with a key and a value. Rejected for now: `ContainerView.element()` and the code that uses it expect one element, and only one type needs it. A third party can offer an own rule with D2.

### D2. `EntryCodegen` is the form of code for two contents

```java
public interface EntryCodegen extends Codegen {
    CodeBlock key(String entry);
    CodeBlock value(String entry);
    CodeBlock weave(EntryRenderContext context);
}
```

`EntryRenderContext` gives the source, the name of the entry, a new name for the variable of the result, and the two bodies. A body is a `ScopeBody`: its local variables, and its value as one expression. `Rule.entries` makes the rule from the source and the two premises. The premises are `EACH` with the names `key` and `value`.

`ScopeBody` is the present `BranchBody` with a name that fits both users. The class is not in a release, so nobody must change. Alternative: a second class with the same two fields. Rejected, because they mean the same.

Alternative: `ScopeCodegen.weave` with a list of bodies. Rejected: it changes each implementor, and a `ScopeCodegen` receives a complete lambda body. A key and a value stand in one lambda, so a body with a `return` does not fit.

The engine renders a step with an `EntryCodegen` in a class of its own beside `BranchStatements`, because `MethodBody` is large. It declares the variable of each body with the reference that the strategy gives. It renders the value with `inline`, so a conversion that needs statements becomes a helper method, as for a branch.

A name comes from the allocator of the method. A fixed name such as `map` is not possible: Java does not permit a lambda parameter with the name of a variable around it, and a map in a map would have both.

### D3. The generated form is one expression

```java
source.entrySet().stream()
        .<Map<UUID, View>>collect(
                LinkedHashMap::new,
                (map, entry) -> map.put(UUID.fromString(entry.getKey()), this.toView(entry.getValue())),
                Map::putAll)
```

If a body has local variables, the lambda has a block: the variables of the key, the variables of the value, and then `put`.

- The type argument of `collect` is necessary. Without it, `javac` finds a `LinkedHashMap<Object, Object>` for a map in a list and refuses the code. With it, the expression has the declared type at each place, so it needs no cast.
- The type argument is the type of the target, with each wildcard replaced by its bound. For `Map<String, ? extends Number>`, it is `Map<String, Number>`, because `put` does not accept a wildcard. It is not made from the key and the value: a `Names<T>` has only one type argument.
- `LinkedHashMap::new` is the part that D6 selects: `TreeMap::new`, `Names::new` or `() -> new EnumMap<>(Color.class)`.
- `$Z` stands before each dot of the chain, as in the other containers.

Alternative: `Collectors.toMap`. Rejected: it throws for a `null` value, and the form with two arguments throws for equal keys and loses the order.

Alternative: a loop in a helper method. Rejected: each other container is a chain on a stream, and the helper would need each ambient value as a parameter.

### D4. The last entry wins, without a check

The author of this project decided this. `put` is what a developer writes by hand, and equal keys come only from the conversion that the author selected.

| Alternative | Why not |
|---|---|
| Throw for a second equal key | possible at a low cost while mapping, but it handles a special case that is the responsibility of the author |
| Compare the sizes at the end | the same, and it cannot name the key |
| Refuse each conversion of a key | it also refuses the many conversions that never give equal keys, such as `UUID` to `String` |

A `Set` already behaves in this way: it can have fewer elements because of equal results (`mapping-structure`). The key keeps the place of the first of the equal entries, because a `LinkedHashMap` does so.

### D5. The place of an error is a list of words

`Spot` replaces the number of elements with a list of the parts, from the outside to the inside: element, key or value. The name of the `EACH` premise gives the part. The text is then "a value of an element of the target 'groups'". `Spot` gives this text, and `RealisationDiagnosticsStage.what` uses it and does not make its own.

`Place.isElement()` stays true for a key and a value: no `defaultValue` applies there.

If the two maps differ only in the nullness of a part, `NullnessCrossing.differentParts` already gives an error for the complete map. Exactly one error must be left, as for a list.

A generated method for two maps is also a candidate for its own source, and it is refused. `Structure.isSaidForSequences` hides this text for two sequences, because a better reason exists. It must do the same for two maps.

### D6. The target selects how the result is created

```mermaid
flowchart TD
  T["type of the target"] --> I{"a map interface<br/>of the JDK?"}
  I -->|yes| L["the class of the table"]
  I -->|no| E{"EnumMap?"}
  E -->|yes| EN["new EnumMap with the class of the key"]
  E -->|no| C{"constructor without parameters,<br/>not abstract?"}
  C -->|yes| N["new"]
  C -->|no| R["refusal: write a method"]
```

A class of its own beside `MapMapping` answers this question. The table for the interfaces uses names, because `SequencedMap` exists only from Java 21, and percolate runs from Java 11.

Alternative: an SPI with one class for each type of map, as `Container` has. Rejected for now: the JDK and the constructor cover the known cases. A third party can offer an own rule for its type, and such an SPI can follow without a break.

Alternative: also look for static factories such as `create()` and `copyOf(Map)`, which many libraries have. Rejected by the author of this project: percolate limits itself to the JDK. A method for the map covers such a type, and the lookup can follow without a break.

The comparator of a sorted source is not kept. The author of this project decided this: a developer knows the collections. It also keeps the source as a value that is read one time.

### D7. A rule can have a warning

`Rule` gets a list of warnings. Each is a function from the `Place` to a text, as in `Refusal.at`. `MapMapping` adds one if the created class is in a small table of classes of the JDK:

| Class | `null` key | `null` value | key must be `Comparable` |
|---|---|---|---|
| `TreeMap` | warning | - | warning |
| `ConcurrentSkipListMap` | warning | warning | warning |
| `ConcurrentHashMap`, `Hashtable` | warning | warning | - |
| `EnumMap` | warning | - | - |

A new stage after the selection walks each selected plan and reports the warnings with the place and the position that an error for this place has. An offer that is not selected gives no warning, so the strategy needs no knowledge of the selection. Equal texts at one position are reported one time.

Alternative: a third kind of `Answer`. Rejected: a warning belongs to one step, and only the engine knows if this step is used.

Alternative: refuse such a target. Rejected by the author of this project: a reminder is sufficient, and percolate cannot know this for each class.

## Risks / Trade-offs

- [A value of the source disappears without an error if two keys become equal] → The author of this project accepts it. The manual says it and shows a method for the complete map.
- [For a `HashMap`, it is not defined which entry wins] → The manual says it.
- [`entry.getKey()` can stand more than one time in the code, for example in a check for `null`] → It is only a read. The rendering must never use it as the name of a parameter of a helper. `BranchStatements.call` makes parameter names from references, but a key and a value have no declared branches, so it does not get one.
- [A `Map` that is now converted by a chain of two methods of the author is then mapped entry by entry] → This follows the rule that a sequence already has. The migration page names it.
- [A `Map` with an unspecified nullness of the value in code without a mark] → The option `percolate.nullness.default` applies, as for a list. With `nullable`, each `ConcurrentMap` without a mark gives a warning. The manual names the solution.
- [A warning stops a build with `-Werror`] → A type that is not `@Nullable`, or a method for the map, solves it. An option for this is not a part of this change.
- [A map refuses `null`, equal values or a key, and percolate does not know it] → The generated code throws. The author of this project decided that the author of the mapper is responsible. The manual says it.
- [A sorted target loses the comparator of the source without a warning] → The same decision. The manual says it.
- [The generated line is long] → `$Z` lets JavaPoet wrap it. The example in the manual shows the result.

## Migration Plan

No mapper must change, except the chain of two methods that `proposal.md` names. A method that converts a complete map stays in use, and the author can remove it if percolate gives the same result. The migration page says for the nullness of a `Map` which methods are not necessary any more.

## Corrections during the implementation

- The new stage for warnings (D7) needs the position of a step. The code for this position moved from
  `RealisationDiagnosticsStage` into the new class `SpotSubjects`. Errors and warnings use the same positions.
- Percolate reports the warnings only if the mapper has no error.
- `Spot.what()` gives the words for the place (D5). `RealisationDiagnosticsStage.what` is removed.
- D5 said that `Structure.isSaidForSequences` must also apply to two maps. It is not changed. The text for a generated
  method is a fallback reason. Percolate shows it only at the place of the missing conversion. For two maps, that place
  is a key or a value, and never the place of the maps. A compile test verifies that there is one error.
- `MapMapping` has three helpers: `MapCreation` selects the class (D6), `MapLimits` gives the warnings (D7), and
  `MapEntries` writes the code (D3).
- `Premise.each(name, element, target)` is the factory for the premise of a key and of a value.
- For a wildcard in the source, percolate reads the upper bound. Without an upper bound, it reads `Object`.
- The variable for the result gets its name from its type, for example `map`, or `map_` if `map` is in use.
- The warning names a return value as "the return value".
- `SubtypeSpec` expected an error for a `Map<String, Integer>` to a `Map<String, Number>`. This pair now has a result,
  and the row moved to `MapMatrixSpec`.

## Corrections after the verification

- D3 replaced each wildcard of the target with its bound, or with `Object`, and did not examine the type parameter of
  the class. For `Bounded<?>` with `Bounded<T extends Number>`, and for `EnumMap<?, C>`, the generated code did not
  compile. `MapCreation` now refuses such a target (D6), and the refusal says to write a type argument.
  - A bound of the parameter accepts a wildcard only if it is `Object`, or if it has no type arguments and the bound of
    the wildcard satisfies it. This also refuses some targets that Java permits, such as a wildcard for a parameter
    `T extends Comparable<T>`. An exact test needs the other type arguments, and percolate does not do it.
  - The key of an `EnumMap` must be an enum. Before, a declared type was sufficient.
