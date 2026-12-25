# Design

## Context

- `structure-by-type` adds a matrix with compiled and executed mappers to both modules. This change removes the rest of its present outcomes.
- The strategies use class literals such as `Flux.class`. Reactor-core is only a compile dependency of the modules, because the consumer has its own version. The processor path of a consumer thus does not contain it.

## Goals / Non-Goals

**Goals:**
- Correct results for each subscription, and the null rules without an exception for reactive types.

**Non-Goals:**
- New conversions, back pressure, schedulers.
- A dependency on reactor-core for the processor path.

## Decisions

### D1. Class names in place of class literals

The strategies name reactive types with a `ClassName` and compare types through the type seam. Alternative: tell the consumer to add reactor-core to the processor path. Rejected: it is easy to forget, and the version could be different from the one of the consumer.

### D2. A collection is a source that can be read again

`Flux.fromIterable(list)` for a `Collection`, and `Flux.fromArray(array)` for an array. `Flux.fromStream` stays only for a `Stream` source, which can be read only one time by its nature.

If a conversion of elements is necessary, it runs in the `Flux`, after the source was opened: `Flux.fromIterable(list).map(...)`. The conversion then also runs for each subscription.

### D3. A Mono that is blocked can be absent

`Mono` is a presence type. "Value or `null`" of `Mono` in `reactor-blocking` is `block()`, which gives `null` for an empty `Mono`. The case for absence of `mapping-structure` then applies without a special rule.

## Risks / Trade-offs

- [The present blocking mappers do not compile] → The error names the solutions, and the migration page has one row for it.
