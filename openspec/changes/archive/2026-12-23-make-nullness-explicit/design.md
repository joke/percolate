# Design

## Context

See proposal.md for the motivation. This change starts after `associate-by-name` and `select-by-cost-only`. It uses these results:

- Each target has at most one source. An `@Ambient` parameter is a source only if the author names it.
- Only the cost selects a plan, and the extraction is correct for cycles.
- A declared default is an assembly with one argument, and the argument owns the source.

These facts of the code control the design:

- Nullness is part of the identity of a `Value`. `T?` and `T!` are different nodes.
- `NullnessCrossing` offers `requireNonNull` for most non-null values and creates a nullable copy of each of them.
- An `Optional` can become a stream of zero or one element. A mapping can thus leave out a value without an error.

An earlier version of this design failed in its first task group. The unfinished code is on the branch `wip/make-nullness-explicit`. A new prototype contains the two changes above and the decisions D1 to D9.

## Goals / Non-Goals

**Goals:**
- One model for `T?` that is equal to the model of `Optional<T>`.
- Strategies know nullness. The solver knows only connections and costs.
- A smaller graph than today.

**Non-Goals:**
- `null` elements in a source container. The element of a child scope stays `NON_NULL`.
- A default for a target behind an empty `Mono`. This is the usual meaning in Reactor.

## Decisions

### D1: `T?` has the same operations as `Optional<T>`

| Operation | `Optional<T>` | `T?` |
|---|---|---|
| wrap | `ofNullable` | no operation |
| map | `map` | **new:** null-safe mapping |
| unwrap with a default | `orElse(d)` | `requireNonNullElse` |
| unwrap that throws | removed | removed |

One new strategy, `NullSafeMapping`, offers the mapping for a `NULLABLE` target. Its source is `NULLABLE` or an `Optional`. The content maps the value that is present, and an absent value gives `null`.

```mermaid
flowchart LR
  S["source: A? or Optional A"] --> N["null-safe mapping<br/>content: A! to B"] --> T["target B?"]
  S -. "no route" .-> X["target B!:<br/>compile error"]
  S --> A["argument B?"] --> C["coalesce, only with a default"] --> D["target B!"]
```

A method that accepts `null` costs less, so it is called directly. This needs no special rule.

For a target without a declared nullness, the strategy offers nothing. In the prototype, such an offer changed `Optional<A>` to `Mono<B>` into a `null` `Mono`, although an empty `Mono` was possible.

### D2: A strategy sees the one source of its demand

**This is a shift in the architecture.** Today a strategy sees only the target. The produce demand now also gives the type and the nullness of the one declared source, or nothing. A strategy can thus examine the structure of the source, which is necessary to decide about nullness.

It is not a list of candidates, and it gives no access to the graph. The engine still connects the ports.

This replaces three parts of the earlier design: the port kind that accepts only a nullable source, the search for a type by a type variable, and the rule for exactly one mapped parameter. The expansion ends, because the source of the content is `NON_NULL` and the strategy offers no second mapping for it.

### D3: One relation decides if a value fits, and it belongs to the SPI

`Nullability` gets one question: does a value with this nullness fit a demand? Only `NULLABLE` for `NON_NULL` does not fit. The engine asks this question when it connects a source and when it lands a result, in the same way as it asks `isSameType`. It contains no other rule about nullness.

Alternative: the engine connects only identical nodes, and a strategy adds a free edge for each permitted change. This was the first idea for the clean model. **Rejected, because it is incorrect for code without null marking.** "Fits" is not transitive: `T?` fits an unknown `T`, and an unknown `T` fits `T!`, but `T?` does not fit `T!`. Free edges can be combined, so a nullable value would get into a non-null target without an error.

### D4: The content of the mapping has the binding of its owner

**This is a shift in the architecture.** Today a child scope has no bindings. The child scope of a null-safe mapping uses the bindings and the inputs of its owner:

- At a binding, the content uses the inputs, for example `format`. The source of the binding is the element of the scope.
- At a return value, the content uses all bindings of the method. The element has the name of the parameter, so a path such as `u.a` starts at the value that is present.

One mechanism then covers conversions and method bodies. Child scopes of containers do not change. The content permits a `null` result, because `Optional.map` accepts it. The branch contains this mechanism.

### D5: An operation that takes over a binding is its only user

`@Nullable V v(@Nullable U u)` with a constant or with `u.a` has two routes: the null-safe mapping, and a direct assembly that ignores a `null` parameter. The direct assembly always costs less, because the mapping contains it. But it gives an object for `null`.

The rule: if an operation takes over the binding of its target (D4), no other operation at that target uses this binding. The engine thus does not land an operation there that has only sub-target ports or no port. The rule does not contain nullness, and it does not depend on the order of the strategies.

Methods that accept `null` are not affected, because they read the source.

Alternatives: a cost. Rejected: the direct assembly is not worse, it is incorrect. A check in each assembly strategy. Rejected: each third-party strategy must repeat it.

### D6: Accessors propagate nullness

The descend demand already gives the nullness of the parent. For a nullable parent, the `Accessor` base offers a null-safe access with a `NULLABLE` result, and with the wrapper type for a primitive. The three built-in accessors do not change.

The access contains a lambda. The name of its parameter must come from the generator, as for each other lambda. The prototype used a fixed name, which can collide.

### D7: An `Optional` is presence, not a sequence

`OptionalContainer` loses `iterate`, and with it the projection to a `Stream`. This is the only way to drop an element without an error. Without it, a nullable result could become an `Optional`, then a stream, and disappear.

The cost: `Optional<T>` to `List<T>` also needs a conversion method now, although no value is lost there. Alternative: refuse only the flattening. Rejected: the engine would need a rule for one container kind.

Two other strategies can leave out an element, and both read the declared source of the demand (D2):

- `Stream.ofNullable` is offered only for a `NULLABLE` source. `Stream.of` is always offered.
- `Mono.justOrEmpty` is offered only for an `Optional` or a `NULLABLE` source. Without this rule, `Flux<A>` to `Flux<B>` left out the `null` results of a conversion, because a `Mono` can be iterated.

One value becomes a `Flux` in the same way as a `Stream`: `Flux.just(x)`, or `Mono.justOrEmpty(x).flux()` for a `NULLABLE` source. The route `Flux.fromStream(Stream.ofNullable(x))` permits only one subscription.

An `Optional` becomes a `Mono` only if the author declared that `Mono` (`ProduceDemand.declaredTarget()`). As an intermediate value of a `Flux`, it left out the empty elements of a `Flux<Optional<T>>`. Thus `Optional<T>` to `Flux<T>` is an error, as `Optional<T>` to `List<T>` is.

A `Flux` cannot contain `null`. `Flux.fromStream` is therefore no offer for a `Flux<@Nullable T>`, and it records a refusal. This closes only the route with a declared nullness. A `null` element of a source or of an unmarked `Stream` is the subject of the change `element-nullness`.

`Mono` keeps its `iterate`: `Mono<T>` to `Flux<T>` is a documented conversion, and an empty `Mono` has no error in Reactor.

### D8: `unwrap` gives `null`, and the weights have an order

`unwrap` renders `orElse(null)`, is total, and has a `NULLABLE` result. The weights must have this order, from low to high: null-safe mapping, mapping of an `Optional` source, `unwrap`. Then `opt.map(conv).orElse("d")` wins over `requireNonNullElse(opt.map(conv).orElse(null), "d")`, and a conversion runs inside the `Optional`. The prototype found equal costs without this order.

### D9: The contradiction is a refusal

Two places find a contradiction, and each records a refusal on the demanded value:

- `NullnessCrossing`, if the source can be absent, the target is not `NULLABLE` and no default is declared. The refusal has no effect if the method has a plan. Thus it is also correct for a target without null marking, for example `int t(@Nullable Integer s)`.
- The engine, if the result of an operation does not fit (D3). If the operation does not read the declared source, the refusal is a fallback, because the method is probably not the one that the author expects.

The message names the target and the three solutions. It does not name a type, because the demanded value can be an intermediate value with a type that the author did not write.

Three corrections of the error report are necessary. Without them, the prototype showed a different error or a generic one:

- The renderer searches all unreachable routes, also in child scopes, and reports the nearest refusal. Today it follows only the first route, and uses a refusal above the miss only at the same location (`associate-by-name`, D5). The new search replaces this rule for all refusals that are not a fallback.
- The refusal of a self-call is a fallback. It is reported only if there is no other refusal and the deepest miss has the same location. Without the second condition, a `View` whose member `name` has no conversion gets the error that a conversion from `User` to `View` is missing. The engine declares the fallback when it records the refusal.
- An option "without an effect" is reported only for a method that has a plan. Today this error hides the real one, for example for a default that cannot be converted.

## Measurement

The documentation mappers of `strategies-builtin`, with the same fixtures, median of six runs in one Gradle daemon:

| | `main` | after `select-by-cost-only` | this change |
|---|---|---|---|
| Operations of `TeamMapper` | 2,283 | 2,254 | 228 |
| Expansion of `TeamMapper` | 204 ms | 208 ms | 25 ms |
| Operations of all 34 mappers | 3,743 | 3,707 | 814 |
| Expansion of all 34 mappers | 429 ms | 423 ms | 179 ms |

These are the numbers of the prototype. The final implementation, with the fixture `TeamMapper` of this table, has 206 operations.

This change also changes the fixture, because its two methods with a `List<Optional<T>>` source no longer compile. The new fixture has two methods with a `List<List<T>>` source. The final measurement uses the new fixture on both sides, with the median of six runs:

| | `main` (`e845cf05`) | this change |
|---|---|---|
| Operations of `TeamMapper` | 5,054 | 699 |
| Expansion of `TeamMapper` | 171 ms | 40 ms |
| Operations of all mappers of the test sources | 6,784 (39 mappers) | 1,501 (41 mappers) |
| Expansion of all mappers of the test sources | 366 ms | 214 ms |

`Set<String> toAllTags(List<List<String>>)` causes 419 of the 699 operations, and `toRoster` causes 176. A nested container is thus still the most expensive case. The change `expand-lazily` is the place for it. The limit of 500 operations in task 6.1 was for the old fixture, and the user accepted 699 for the new one.

The number of operations is exact. The times are approximate. The nullable copies and the streams of an `Optional` caused most of the graph.

## Risks / Trade-offs

- [The prototype ran the integration suites, but no unit specs, PMD or mutation tests] → 21 integration tests failed, and each one expects a behaviour that this change removes. Task group 5 updates them.
- [Many mappers of a user stop compiling at the same time] → The error names the solutions, and the manual has a migration section.
- [In code without null marking, `List<Optional<T>>` to `List<T>` keeps a `null` for an empty element; today it leaves the element out] → This follows from the rule for an undeclared target. The migration section names it.
- [In code without null marking, a conversion method can get `null` from an empty `Optional`; today `orElseThrow` throws first] → The same rule applies to a nullable getter today. The migration section names it.
- [A lambda in the generated code can have problems with wildcard types] → Task 2.1 contains a compile test for a wildcard type.
- [The search for the nearest refusal shows an irrelevant refusal] → Task 3.4 tests the text for each kind of error.

## Migration Plan

The release notes and the commit footer name each new compile error. `default T required(@Nullable T t)` with `Objects.requireNonNull` restores the exception for a type. No option restores the old behaviour.
