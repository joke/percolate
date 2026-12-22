# Design

## Context

Each strategy declares the nullness of its result in `OperationSpec.outputNullness`. The source path descent reads this value, but the landing of a target operation does not. `OperationLander.outputOf` names the demanded value, so a `NULLABLE` result counts as `NON_NULL`.

`NullnessCrossing` cannot correct this. Its input port is `BY_TYPE`/`DECLINE`, which binds only a source value that is already in scope. The result of another operation is not such a value.

A prototype in a scratch clone tested this design. All integration suites of `processor`, `strategies-builtin`, `reactor` and `reactor-blocking` passed, and so did the `percolate-smoke` tests. Unit specs with strict mocks need new expectations. Pitest and the lint checks did not run.

```mermaid
flowchart LR
  subgraph today
    A1[A] --> C1["conv(A) : B?"] --> T1["slot : B!"]
  end
  subgraph new
    A2[A] --> C2["conv(A) : B?"] --> V2["B? at the same location"] --> R2[requireNonNull or coalesce] --> T2["slot : B!"]
  end
```

## Goals / Non-Goals

**Goals:**
- The engine honours the declared nullness of each result.
- The generated code for existing guarded sources does not change.

**Non-Goals:**
- `null` elements in a source container. The element input of a child scope stays `NON_NULL`.
- The empty slot name in the guard message for a mapper return value. This text exists today.
- The selection of the source, and endless self-calls. The changes `bind-only-the-declared-source` and `refuse-endless-self-calls` correct them first.

## Decisions

### D1: The engine refuses a nullable result for a non-null demand

An operation with a `NULLABLE` result does not land on a `NON_NULL` value. All other combinations land as before, and `UNKNOWN` stays lenient. The check does not know any strategy, so it also covers third-party strategies. The refusal is silent, because the crossing offers the correct path.

This is not a shift in the architecture. Nullness is already part of the identity of a `Value`, and the engine still builds no operation.

Alternative: add `requireNonNull` in `MethodCallBridge`. Rejected: it copies the logic for defaults, and third-party strategies stay incorrect.

### D2: The crossing offers a second form with a produced input

`NullnessCrossing` keeps its current forms. After them, it offers the guard and the scalar coalesce again, with a `BY_TYPE`/`MINT` input port. The engine then demands the nullable value at the same location, and all strategies can produce it.

Two details are important:
- **Order:** the new forms come last. An equal cost then selects the current form, and existing output stays the same.
- **Port name:** the new port has its own name. `SpecDeduplicator` compares the label, the types and the port names, so an equal name removes the new form.

Alternatives that the prototype rejected:
- Change the current ports to `MINT`. An `Optional` source with a default then renders `requireNonNullElse(opt.orElse("x"), "x")`.
- Change the ports and put the `Optional` form first. The `AccountMapper` example of the manual then filled `displayName` from `nickname`.

### D3: The totality rule selects the method

`requireNonNull` is a partial operation. Thus a method with a non-null result wins over a guarded method, without a new rule. A coalesce is total. Thus, with a `defaultValue`, two methods compete by cost and order as before.

### D4: Elements have their own nullness

Today, each container declares its target element as `NON_NULL`. With D1 alone, a `List<@Nullable B>` loses its `null` elements, and an `Optional` throws instead of becoming empty.

- `ProduceDemand` gets `elementNullness(TypeMirror)`. The processor resolves it with the single `NullabilityResolver`, at the type that declares the mapper method. Thus an explicit `@Nullable` element is `NULLABLE`, and an element in code without null marking is `UNKNOWN`.
- `StreamMap` uses this value for the target element of `map`.
- `Container.mapPresence` uses `wrapNullness()`. It is `NULLABLE` for `Optional`, because `Optional.map` accepts `null`. It stays `NON_NULL` for `Mono`.
- `FluxMap` stays `NON_NULL`, because Reactor rejects `null` elements. D5 then leaves out the `null` results.

The scope for the marking is the mapper, not the target class. An explicit `@Nullable` works in both cases. Only an unannotated element of a target class with a different marking gets the marking of the mapper.

### D5: A non-null list or Flux leaves out null results

For a list of non-null elements, two plans exist: a guard that throws, and `flatMap(a -> Optional.ofNullable(conv(a)).stream())`. The second plan is total, so the current rule in `plan-extraction` selects it. This is the same rule that drops an empty `Optional` element.

A `Flux` behaves in the same way when the stream strategies are present. The plan is `flatMap(a -> Flux.fromStream(Optional.ofNullable(conv(a)).stream()))`. A test with the real strategies showed this. An earlier version of this design expected a guard.

The alternative is to throw. It needs a special rule against the general selection, so this design does not use it.

## Risks / Trade-offs

- [A list becomes shorter without an error] → The manual states this rule. A user can declare `List<@Nullable B>` to keep the `null` elements.
- [Existing mappers start to throw] → The release notes and the commit footer state the change. A `@Nullable` slot or a `defaultValue` removes the exception.
- [The graph gets larger, because most non-null demands get a nullable twin] → The value identity limits this to one twin for each value. See the measurements below.
- [The gate removes the direct call, and an endless self-call wins] → This occurred for `List<B> map(List<A>)` and `Flux<B> map(Flux<A>)` with a `@Nullable` conversion. `refuse-endless-self-calls` removes that plan. A test with all three changes together gave correct code for both mappers.

## Measurements

Annotation processing of the example mappers, median of a warm JVM. The baseline is `refuse-endless-self-calls`.

| Example | Edges before | Edges after | Time before | Time after |
|---|---|---|---|---|
| `AccountMapper` (no container) | 115 | 163 | 138 to 153 ms | 147 to 157 ms |
| `TeamMapper` (five container methods) | 789 | 3630 | 224 to 247 ms | 375 to 402 ms |
| `TeamMapper`, no produced guard for a `Stream` | 789 | 1340 | 224 to 231 ms | 251 to 273 ms |

A container mapping owns an element scope. The nullable twin of an intermediate `Stream` creates each of these scopes again, on each level. The last row avoids this, but a conversion method with a `@Nullable Stream` result for a non-null target is then a compile error.

Decision: keep the full design and accept the longer compile time for mappers with many containers. The last row is rejected, because it makes a valid mapper fail. A later change can make the graph operations faster, for example by not creating the same element scope twice. `Flux` mappers were not measured.
