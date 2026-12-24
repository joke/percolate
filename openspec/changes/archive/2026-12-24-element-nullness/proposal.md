# Proposal

`align-nullness-with-jspecify` corrected how percolate reads nullness, and left only two states: nullable and non-null. This change makes percolate strict about which value fits which target, also for the elements of a container. It contains new compile errors, so it must be complete before the release of 2.0.0.

## Why

The nullness of a value is explicit, but it does not apply to the elements of a source. Percolate assumes that each element of a source is present. A test with `@NullMarked` mappers showed these results:

| Source | Target | Generated code | Problem |
|---|---|---|---|
| `List<@Nullable String>` | `List<String>` | `return s;` | the target contains `null` |
| `List<@Nullable String>` | `Set<String>` | `s.stream().collect(…)` | the target contains `null` |
| `List<@Nullable String>` | `List<Integer>` with `Integer conv(String s)` | `.map(string -> this.conv(string))` | `conv` gets `null` |
| `List<@Nullable String>` | `List<@Nullable Integer>` with the same `conv` | `.map(string -> this.conv(string))` | `conv` gets `null`; the correct result is a `null` element |
| `List<@Nullable String>` | `Integer` with `Integer size(List<String> s)` | `this.size(s)` | the method gets a list with `null` |
| `List<@Nullable String>` | `Flux<String>` | `Flux.fromStream(s.stream())` | Reactor throws, because a `Flux` cannot contain `null` |
| `Integer` | `List<String>` with `List<@Nullable String> names(Integer i)` | `this.names(i)` | the target contains `null` |
| `List<@Nullable List<String>>` | `List<String>` | `s.stream().flatMap(list -> list.stream())` | throws for a `null` list |

The compiler reports nothing in all eight cases.

The cause is that a type and its nullness are two separate values in the model, and that the model has three different answers to the question "is this the same type?":

- The key of a value uses the text of the type. This text contains `@Nullable` on an element, but not the effect of `@NullMarked`.
- The connection of a source uses `isSameType`, which ignores annotations.
- The result of a method uses `isAssignable`, which also accepts a subtype.

More tests showed further errors. Most of them have the same or a related cause:

| Case | Result today | Correct result |
|---|---|---|
| target `List<@Nullable Integer>` or `List<Integer>` in a class, and a different null marking of the mapper | the mark of the mapper decides | the mark of the class decides |
| `Number m(Integer s)` | compile error | `return s;` |
| `List<String> m(ArrayList<String> s)` | compile error | a copy of the list |
| `List<String> m(List<String> s)` | `return s;`: a later change of one list also changes the other one | a copy of the list |
| `String[] m(List<String> s)`, or `Integer[] m(String[] s)` with a conversion | the generated code does not compile | an array of the target type |
| source with `String getX()` and `public int x`, target `int x` | compile error, because only the getter is examined | uses the field |
| `String` to `LocalDate` with a `format`, and an unrelated method `LocalDateTime x(String)` in the mapper | compile error: `format` has no effect, because the route through the method wins | parses with the `format` |
| `percolate.nullness.default=nullable`, no null marking, `Flux<A>` to `Flux<B>` | compile error, because the elements of the target count as nullable | the elements of a `Flux` are never `null`; a conversion method without a mark still counts as nullable |
| the same option, `String` to `List<String>` | compile error: a list with one `null` element and a `null` list have the same cost | `null` gives `null` |

## What Changes

**One value for a type and its nullness**

- **BREAKING**: a new SPI value `TypeUse` contains the type of the compiler, its nullness, and a `TypeUse` for each type argument or array component. It replaces each pair of a type and a nullness in the SPI and in the graph.
- A `TypeUse` is read one time, at the place that declares the type: the class of the source, the class of the target, or the mapper method. A demand does not answer questions about nullness any more.
- The nullness of each type argument, at each depth, is a part of the identity of a value.

**Nullness of elements**

- **BREAKING**: a source element that can be `null`, for a target element that is not nullable, is a compile error. This applies to an element mapping, a plain assignment, the argument of a method and the result of a method.
- **BREAKING**: the nullness of each type argument and array component must be equal, at each depth and for each generic type. `List<String>` to `List<@Nullable String>` is thus an element mapping and not `s`. A type that percolate cannot convert, such as `Map<String, Address>` to `Map<String, @Nullable Address>`, needs a method of the author.
- An element mapping gives a `null` element for a `null` element if the target permits it, and it does not call the conversion. This is the rule for a single value.
- A method that accepts `null` gets the element directly.
- **BREAKING**: to flatten a container whose inner containers can be `null` is a compile error.
- No option leaves out `null` elements. An author who wants this writes a method.
- The content of an `Optional`, a `Mono` and a `Flux` is never `null`. `percolate.nullness.default` does not apply to it. A strategy module declares such types.

**Containers are always copied**

- **BREAKING**: a source container never becomes a target. The generated code makes a new one, as MapStruct does: `new ArrayList<>(s)`, `new LinkedHashSet<>(s)`, `new LinkedHashMap<>(s)` or `s.clone()`. This applies to `List`, `Set`, `Collection`, `Map` and each array, also if the types and the nullness are equal.
- The copy is not deep: the elements are passed on, as for each other object.
- The argument of a method and the result of a method are not copied, because the author decides there.
- An `Optional`, a `Stream`, a `Mono` and a `Flux` are passed on, because no one can change their content.
- An element mapping into an array generates code that compiles.

**Subtypes**

- A value of a subtype fits a demand for its supertype. This also applies to the source of an element mapping, for example `ArrayList<A>` to `List<B>`.
- `List<Integer>` does not fit `List<Number>`, as in Java. An element mapping converts it.
- If more than one method accepts the source, the method with the more specific parameter wins, as in Java.

**Accessors**

- If a source has several accessors for one name, each of them is a possible route, and the cost of the complete plan decides. A strategy still sees exactly one source.

**Parsing with a `format`**

- A parse with a declared `format` is a normal conversion and not a partial operation. The rule for partial operations protects against a risk that percolate selects, but here the author selects it. A blocking read stays a partial operation.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `nullability`: the nullness of a type argument, the place where it is read, the types whose content is never `null`, and the equality of type arguments.
- `graph-model`: the identity of a value, and the examples of a partial operation.
- `graph-expansion`: the relation "fits", the source of a subtype, and more than one source value for one path.
- `source-path-resolution`: several accessors with different types.
- `polymorphic-conversion`: a type variable takes the nullness of its match, and a template matches a subtype.
- `container-expansion`: the null-safe mapping of an element, the copy of a container, arrays as a target, and the refusal to flatten.
- `container-codegen-spi`: the snippet that closes a container gets the target type.
- `callable-method-discovery`: the more specific method, and the place where the nullness of a method is read.
- `ambient-parameters`: the relation "fits" for an ambient value.
- `expansion-strategy-spi`: `TypeUse`, and how a strategy reads a type.
- `reactor-containers`: the content of a `Flux` and a `Mono`.
- `temporal-conversion`: a parse with a `format` is a normal conversion.
- `type-conversion`: two texts name `ProduceDemand.target()` instead of the removed `targetType()`.
- `plan-extraction`: the examples of a partial operation do not name the parsing of a text any more.
- `user-manual`: the rules for elements and subtypes, and the migration.

## Impact

- `processor`: `Value`, the matching of sources and type variables, the child scopes, the descent of a source path, the resolver, and the text of errors. **This is a change in the core model**, because each comparison of two types is affected.
- `spi`: ports, `OperationSpec`, `ChildScopeSpec`, both demands, `ResolveCtx`, and the container and accessor bases. `DeclaredSource`, `nullnessOf` and `elementNullness` are removed. **Each author of a strategy is affected.**
- `strategies-builtin`, `reactor`, `reactor-blocking`: most strategies.
- Users: mappers with `@Nullable` elements in the source can stop compiling. Each of them can pass on a `null` today. The generated code of each mapper that passes on a container changes. A mapper with `percolate.nullness.default=nullable` is affected more, because each element without a mark is then nullable.

## Not in this change

- An option for a binding that permits to pass on a container without a copy. The user plans it as a separate change. The copy is the default, so the option can be added without a new breaking change.
- The conversion of the keys and values of a `Map`. This change only copies a `Map`.
- A copy for other types, for example an `ArrayList` or a `SortedSet` as the target. Percolate passes them on.
