# Design

## Context

See proposal.md for the motivation. These facts control the design:

- Nullness is part of the identity of a `Value`. `T?` and `T!` are different nodes.
- `NullnessCrossing` offers `requireNonNull` and `coalesce`. Each has a form for an in-scope source and a form for a produced value.
- The produced form gives a nullable copy of most non-null values. For mappers with many containers this increased the compile time by about 68 percent (see `2026-12-22-guard-nullable-results`).
- Bindings and inputs are looked up by method scope. A child scope sees none of them today.
- A prototype with a strategy for the null-safe mapping corrected four of the five wrong cases for bindings. The prototype did not cover method bodies and paths.

## Goals / Non-Goals

**Goals:**
- One model for `T?` that is equal to the model of `Optional<T>`.
- A graph that is smaller than today.

**Non-Goals:**
- `null` elements in a source container. The element of a child scope stays `NON_NULL`.
- A default for a nullable target behind a conversion. It has no effect today, and the processor reports it.
- An empty `Mono` in a `Flux`. This is the usual meaning in Reactor.

## Decisions

### D1: `T?` has the same operations as `Optional<T>`

| Operation | `Optional<T>` | `T?` |
|---|---|---|
| wrap | `ofNullable` | no operation |
| map | `map` | **new:** null-safe mapping |
| unwrap with a default | `orElse(d)` | `requireNonNullElse` |
| unwrap that throws | removed | removed |

The null-safe mapping is one more strategy: `B? <- A?` with the content `A! -> B!`. It is total. Without `requireNonNull` it is the only path for a nullable source with a non-null conversion. A method that accepts `null` costs less, so it wins without a special rule.

```mermaid
flowchart LR
  S["A? source"] --> N["null-safe mapping<br/>content: A! to B!"] --> T["B? target"]
  S -. "no path" .-> X["B! target:<br/>compile error"]
  N --> V["B?"] --> C["coalesce, only with a default"] --> D["B! target"]
```

Alternative: the developer declares a nullable method for each conversion. Rejected: it doubles the number of methods, and it has no solution for built-in conversions.

### D2: The content of the mapping has the binding of its owner

**This is a shift in the architecture.** Today a child scope has no bindings. For the null-safe mapping, the child scope uses the bindings and inputs of its owner:

- At a binding, the content uses the inputs, for example `format`. The source of the binding is the element of the scope.
- At the return value of a method, the content uses all bindings of the method. The element of the scope has the name of the parameter, so a path such as `u.a` starts at the non-null value.

One mechanism then covers conversions and method bodies. Child scopes of containers do not change.

Alternative: write `if (u == null) return null;` in the generator. Rejected: the generator must not know nullness (`code-generation`), and there would be two mechanisms.

The first task group proves this decision. If it fails, stop and ask.

### D3: A port that demands a nullable source

In the first prototype, the expansion did not end: the content of a mapping contained the next mapping, because a non-null source also satisfies a nullable port. A new kind of port binds only a `NULLABLE` source. The content has a `NON_NULL` source, so a second mapping cannot start. The port never creates an intermediate value.

At a return value, the port binds only if the scope has exactly one input that is not a named input. Thus the rule for one mapped parameter needs no knowledge of `@Ambient` in the engine.

### D4: Accessors propagate nullness

The descend demand already gives the nullness of the parent. The `Accessor` base joins it with the nullness of the member (`Nullability.join`). For a nullable parent it offers a null-safe form with the wrapper type for a primitive. The three built-in accessors get this from the base.

### D5: An `Optional` is presence, not a sequence

`OptionalContainer` loses `iterate`, and with it the projection to a `Stream`. This is the only way to drop an element without an error. Without it, a nullable result could become an `Optional`, then a stream, and disappear.

The cost: `Optional<T>` to `List<T>` also needs a conversion method now, although no value is lost there. Alternative: refuse only the flattening. Rejected: the nullable result can still take the path through a wrapped `Optional`, so the engine would need a rule for one container kind.

### D6: `unwrap` gives `null`

`unwrap` renders `orElse(null)`, is total, and declares a `NULLABLE` result. For a target without a declared nullness this replaces `orElseThrow`. It agrees with the rule for a nullable source, which also passes through to such a target.

### D7: The engine records the contradiction

A refused `NULLABLE` result and a nullable source that cannot bind a non-null port are recorded as refusals on the demanded value. The existing renderer reports them at the deepest miss. The message uses only port vocabulary and the three solutions. The refusal is transient, as each unrealised plan is.

### D8: One coalesce form for a scalar

The two forms for an in-scope source and a produced value become one form, which binds the source or demands a produced value. For an `Optional` source, `orElse(d)` stays the cheapest path, because the scalar form needs an additional `unwrap`.

## Risks / Trade-offs

- [D2 needs more changes in the expansion than expected] → The first task group is a proof with a stop rule.
- [A complete method body, for example a `switch` for an enum, must render inside the mapping] → A lambda block can contain it. A compile test covers each switch style.
- [The mapping adds nodes to the graph] → It applies only to nullable sources. The nullable copies for `requireNonNull` are removed. Task 6.1 measures both effects.
- [Many mappers of a user stop compiling at the same time] → The error names the solutions, and the manual has a migration section.
- [Reactor conversions use an `Optional` as a stream] → The integration suites of `reactor` and `reactor-blocking` run in the group that removes `iterate`.

## Migration Plan

The release notes and the commit footer name each new compile error. `default T required(@Nullable T t)` with `Objects.requireNonNull` restores the exception for a type. No option restores the old behaviour.
