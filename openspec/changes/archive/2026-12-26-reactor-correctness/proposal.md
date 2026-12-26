# Proposal

**Order: 6 of 8, after `structure-by-type`.** It does not depend on `binding-tree` and `accessible-members`.

## Why

The reactor modules have defects that only appear at run time or with a different build. `structure-by-type` already removes the reduction to one value. With only the `reactor` module, no mapper blocks. With `reactor-blocking`, a mapper can block when its method is called, also for a `Mono` or `Flux` target, and the manual warns about it. The defects below stay.

## What Changes

- A `Flux` from a `List`, a `Set` or an array can be subscribed more than one time. Today, the second subscription throws an exception.
- The null rules apply to a blocking call. An empty `Mono<T>` that feeds a non-null `T` is a compile error, as for `Optional<T>`. Today, the target gets `null`.
- The reactor modules work if reactor-core is not on the annotation processor path, as the manual shows it.
- A `Mono<Optional<A>>` for an `Optional<B>` is flattened with `reactor-blocking`. Before, it was refused.
- An `Optional<Mono<A>>` for a `Mono<B>` gives code that compiles.
- A sequence of the SPI can read a source sequence itself (`Sequence.read`).
- The manual and the specs state which targets block with `reactor-blocking`. The behaviour does not change.

## Capabilities

### Modified Capabilities

- `reactor-containers`: subscriptions, absence of a blocking result, the targets that block, and the processor path.
- `container-codegen-spi`: a target sequence can read a source itself.

## Impact

- `reactor`, `reactor-blocking`: strategies and code snippets.
- `spi`, `strategies-builtin`: `Sequence.read`, the element mapping, and the adoption of a presence value.
- **BREAKING**: a `Mono<T>` for a non-null `T` with `reactor-blocking` needs a `@Nullable` target or a `defaultValue`.
