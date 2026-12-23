# Proposal

**Status: proposal only.** Do not start it before `make-nullness-explicit` is archived. It contains new compile errors, so it must be complete before the release of 2.0.0.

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

The cause is the identity of a value in the graph. It contains the nullness of the value itself, but not the nullness of its type arguments. `List<@Nullable String>` and `List<String>` are thus the same type.

## What Changes

- **BREAKING**: a source element that can be `null`, for a target element that is not `@Nullable`, is a compile error. This applies to an element mapping, a plain assignment and the argument of a method.
- An element mapping gives a `null` element for a `null` element if the target permits it, and it does not call the conversion. This is the rule that `make-nullness-explicit` has for a single value.
- A method that accepts `null` gets the element directly.
- The nullness of an element applies at each depth, for example to `List<List<@Nullable String>>`.
- A `Flux` accepts no element that can be `null`. This replaces the special rule for `Flux<@Nullable T>` from `make-nullness-explicit`.
- Without null marking, percolate continues to pass elements through unchanged.
- No option leaves out `null` elements. An author who wants this writes a method.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `nullability`: the nullness of a type argument, and the relation "fits" for a container.
- `graph-model`: the identity of a value.
- `graph-expansion`: the connection of a source, and the nullness of the element in a child scope.
- `polymorphic-conversion`: a type variable that matches an element gets its nullness.
- `container-expansion`: the null-safe mapping of an element.
- `expansion-strategy-spi`: how a strategy declares the nullness of an element.
- `reactor-containers`: the rule for a `Flux`.
- `user-manual`: the rules for elements, and the migration.

## Impact

- `processor`: `Value`, the matching of sources and type variables, the child scopes, and the text of errors. **This is a change in the core model**, because each comparison of two types is affected.
- `spi`: ports, `ChildScopeSpec` and `ProduceDemand.elementNullness`. Authors of container strategies are affected.
- `strategies-builtin`, `reactor`, `reactor-blocking`: the element mappings.
- Users: mappers with `@Nullable` elements in the source can stop compiling. Each of them can pass on a `null` today.

## Questions for the design

- Is the nullness of the elements a part of the identity of a value, or a part of the relation "fits"? The first can increase the number of values in the graph, and a nested container is already the most expensive case (see the measurement in `make-nullness-explicit`). The second is not transitive.
- `List<String>` fits `List<@Nullable String>` for reading only, because the receiver can add `null` to the same list. Is `return s;` correct in this case, or is a copy necessary?
- Does the rule apply to each type argument, or only to the element of a container that a strategy knows? An example is `Map<String, @Nullable Address>`, which no strategy converts.
- Do the annotations of a type argument survive for used types from a compiled class file? A test must answer this first.
- Is the unmarked case with a `Flux` an error? `List<Optional<T>>` to `Flux<T>` can put `null` into the `Flux` there.
