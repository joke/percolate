# Proposal

## Why

Percolate converts a `List<A>` to a `List<B>`, but it only copies a `Map`. For a `Map<String, A>` and a `Map<String, B>`, the author must write a method for the complete map, although percolate can convert an `A` to a `B`. MapStruct converts such maps without a declaration.

## What Changes

- Percolate maps a `Map<K, V>` to a `Map<K2, V2>` entry by entry. The key and the value are each converted with the same rules as an element of a list.
- The type of the target selects the class of the result. `Map` gives a `LinkedHashMap`, `SortedMap` gives a `TreeMap`, and `LinkedHashMap` gives a `LinkedHashMap`. The target can be each map interface of the JDK, an `EnumMap`, and each class that implements `Map` and has a constructor without parameters.
- If two keys become equal through their conversion, the last entry in the order of the source wins, as with `Map.put`. Percolate does not check for this and does not report it. The author who selects the types of the keys is responsible.
- An author who needs a check or a merge writes a method for the two map types. Percolate calls such a method before it maps the entries, as it does today.
- The key and the value each have their own JSpecify nullness, with the rules for the elements of a list. A `null` key or a `null` value stays `null` if the target permits it, else the mapper does not compile.
- Percolate gives a warning if the class of the result is a known class of the JDK that cannot hold the declared keys or values: `null` in a class that refuses it, or keys that are not `Comparable` in a sorted map. For each other class, this is the responsibility of the author.
- A sorted result has the natural order of its keys. Percolate does not keep the comparator of the source.
- An error for a key or a value says "a key of the target" or "a value of the target".
- The source can be each subtype of `Map`.
- The SPI gets one new form of code for a step that converts a key and a value, and a rule can have a warning.
- **BREAKING** (SPI, not in a release yet): `BranchBody` gets the name `ScopeBody`, because it is not only for branches any more.

Not in this change:

- A target of a third party that is an interface, or a class without such a constructor, for example one with a static factory. It needs a method.
- The same selection of a class for a list or a set, such as `ArrayList` or `SortedSet`.
- A copy for two equal types such as `TreeMap<K, V>`. Percolate passes on such a value, as it does today.
- A `Map` to or from a bean, or to or from a list of entries.
- A `Collection` as a sequence. It stays a type that is only copied.
- An option or an annotation for keys that become equal.

## Capabilities

### New Capabilities

- `map-conversion`: how percolate converts a map: its keys, its values, the class of the result, `null`, keys that become equal, the errors and the warnings.

### Modified Capabilities

- `mapping-structure`: the case of two sequences also applies to two maps.
- `container-codegen-spi`: a step can convert two contents, a key and a value, and it can have a warning.
- `behaviour-matrix`: rows for maps.
- `user-manual`: the page for collections shows the conversion of a map.

## Impact

- `spi`: one codegen interface, one factory in `Rule`, one in `Premise`, the warning of a rule, and the new name of `BranchBody`.
- `strategies-builtin`: one strategy. `SubtypeRendering` uses the new name.
- `processor`: the code generation of a step with two bodies, the words for the place of an error, and the report of the warnings of a selected plan. The search and the costs do not change.
- A mapper that compiles today can change in one case: a `Map` that becomes a different `Map` only through a chain of two or more methods of the author. It is then mapped entry by entry.
- A build with `-Werror` fails for a warning of percolate. A type that is not `@Nullable`, or a method for the map, solves it.
- There is no new dependency.
