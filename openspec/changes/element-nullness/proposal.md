# Proposal

**Status: proposal only.** Do not start it before `expand-lazily` is archived. It contains new compile errors, so it must be complete before the release of 2.0.0.

`expand-lazily` changes the internal model without a visible effect. This change contains all visible corrections: percolate becomes strict about which value fits which target.

## Why

`make-nullness-explicit` makes the nullness of a value explicit, but it does not apply to the elements of a source. Percolate assumes that each element of a source is present. A test with `@NullMarked` mappers showed these results, on `main` and with `make-nullness-explicit`:

| Source | Target | Generated code | Problem |
|---|---|---|---|
| `List<@Nullable String>` | `List<String>` | `return s;` | the target contains `null` |
| `List<@Nullable String>` | `Set<String>` | `s.stream().collect(…)` | the target contains `null` |
| `List<@Nullable String>` | `List<Integer>` with `Integer conv(String s)` | `.map(string -> this.conv(string))` | `conv` gets `null` |
| `List<@Nullable String>` | `List<@Nullable Integer>` with the same `conv` | `.map(string -> this.conv(string))` | `conv` gets `null`; the correct result is a `null` element |
| `List<@Nullable String>` | `Integer` with `Integer size(List<String> s)` | `this.size(s)` | the method gets a list with `null` |
| `List<@Nullable String>` | `Flux<String>` | `Flux.fromStream(s.stream())` | Reactor throws, because a `Flux` cannot contain `null` |

The compiler reports nothing in all six cases.

The cause is that the model has three different answers to the question "is this the same type?":

- The key of a value uses the text of the type. This text contains `@Nullable` on an element, but not the effect of `@NullMarked`.
- The connection of a source uses `isSameType`, which ignores annotations.
- The result of a method uses `isAssignable`, which also accepts a subtype.

More tests showed further errors. Most of them have the same or a related cause:

| Case | Result today | Correct result |
|---|---|---|
| `@Nullable String getName()` in a compiled class, for a non-null target, JDK 17 and 21 | compiles, and the target gets `null` | compile error, as on JDK 25 |
| target `List<Integer>` in a `@NullMarked` class, unmarked mapper, conversion with a `@Nullable` result | compiles, and the target contains `null` | compile error |
| the same target in an unmarked class, `@NullMarked` mapper | compile error | no error |
| `Number m(Integer s)`, or `List<String> m(ArrayList<String> s)` | compile error | `return s;` |
| source with `String getX()` and `public int x`, target `int x` | compile error, because only the getter is examined | uses the field |
| `String` to `LocalDate` with a `format`, and an unrelated method `LocalDateTime x(String)` in the mapper | compile error: `format` has no effect, because the route through the method wins | parses with the `format` |

## What Changes

**Nullness of elements**

- The nullness of each type argument, at each depth, is a part of the type of a value and thus of its identity. It is stored next to the type and does not replace it.
- The nullness is read at the place that declares the type: the class of the source, the class of the target, or the mapper method. Today the nullness of a target element comes from the mapper.
- **BREAKING**: a source element that can be `null`, for a target element that is not `@Nullable`, is a compile error. This applies to an element mapping, a plain assignment and the argument of a method.
- An element mapping gives a `null` element for a `null` element if the target permits it, and it does not call the conversion. This is the rule that `make-nullness-explicit` has for a single value.
- A method that accepts `null` gets the element directly.
- A `Flux` accepts no element that can be `null`. This replaces the special rule for `Flux<@Nullable T>` from `make-nullness-explicit`.
- Without null marking, percolate continues to pass elements through unchanged.
- No option leaves out `null` elements. An author who wants this writes a method.

**One relation "fits"**

- One relation decides if a value can be used for a demand. It compares the type and the nullness, also of the elements. The connection of a source, the argument of a method, an ambient value and the result of a method all use it.
- A value of a subtype fits a demand for its supertype.

**Annotations in compiled classes**

- `@Nullable` in a compiled class has the same effect on each supported JDK. If percolate cannot read it, it does not ignore this silently.

**Accessors**

- If a source has several accessors for one name, each of them is a possible route, and the cost of the complete plan decides. Today the search continues only with the cheapest accessor, also if its type does not fit.

**Parsing with a `format`**

- A parse with a declared `format` is a normal conversion and not a partial operation. The rule for partial operations protects against a risk that percolate selects, but here the author selects it. A blocking read stays a partial operation.
- The search then needs fewer demands for a date: two and not eight in the test.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `nullability`: the nullness of a type argument, the place where it is read, the relation "fits", and annotations in compiled classes.
- `graph-model`: the identity of a value, and the examples of a partial operation.
- `graph-expansion`: the connection of a source, and the nullness of the element in a child scope.
- `source-path-resolution`: several accessors with different types.
- `polymorphic-conversion`: a type variable that matches an element gets its nullness.
- `container-expansion`: the null-safe mapping of an element.
- `expansion-strategy-spi`: how a strategy declares the nullness of an element.
- `reactor-containers`: the rule for a `Flux`.
- `temporal-conversion`: a parse with a `format` is a normal conversion.
- `plan-extraction`: the examples of a partial operation do not name the parsing of a text any more.
- `user-manual`: the rules for elements and subtypes, the requirements for the JDK, and the migration.

## Impact

- `processor`: `Value`, the matching of sources and type variables, the child scopes, the descent of a source path, `JspecifyNullabilityResolver`, and the text of errors. **This is a change in the core model**, because each comparison of two types is affected.
- `spi`: ports, `ChildScopeSpec` and `ProduceDemand.elementNullness`. Authors of container strategies are affected.
- `strategies-builtin`, `reactor`, `reactor-blocking`: the element mappings. In `strategies-builtin` also `TemporalFormat` and `LegacyTemporalFormat`.
- Users: mappers with `@Nullable` elements in the source can stop compiling. Each of them can pass on a `null` today. On JDK 17 and 21, this also applies to mappers with a `@Nullable` member of a compiled class.

## Decided

- The nullness of the elements is a part of the identity of a value (user, 2026-12-23). The relation "fits" is also necessary, because a value and its demand can have a different identity and still fit. The relation is not transitive.
- The effect on the size of the graph is probably small, because additional values exist only where the nullness of an element is different. This is not measured.
- A parse with a declared `format` is a normal conversion (user, 2026-12-23). A prototype passed the integration tests of the built-in strategies.

## Questions for the design

- **How does percolate read `@Nullable` from a compiled class on JDK 17 and 21?** The compiler does not show these annotations (tested with 17.0.20.1 and 21.0.8; 25.0.2 shows them). With the compiler flag `-XDaddTypeAnnotationsToSymbol=true` they are visible on both versions, but percolate itself is not tested with it. The alternatives are a documented flag, a message if the flag is missing, or reading the class file.
- `List<String>` fits `List<@Nullable String>` for reading only, because the receiver can add `null` to the same list. Is `return s;` correct in this case, or is a copy necessary?
- Does the rule apply to each type argument, or only to the element of a container that a strategy knows? An example is `Map<String, @Nullable Address>`, which no strategy converts.
- Is a `List<Integer>` a fit for a `List<Number>`? The Java type system says no, so a conversion of each element is necessary. An element mapping can do this if a subtype fits.
- If two methods accept the source, one with its exact type and one with a supertype, the nearer one must win. The result of a method already has such a distance. Does the parameter use the same one?
- Is the unmarked case with a `Flux` an error? `List<Optional<T>>` to `Flux<T>` can put `null` into the `Flux` there.
