# Proposal

**Order: 6 of 8, after `structure-by-type`.** It does not depend on `binding-tree` and `accessible-members`.

## Why

The reactor modules have defects that only appear at run time or with a different build. `structure-by-type` already removes the reduction to one value and the blocking call while a `Mono` is built. The defects below stay.

## What Changes

- A `Flux` from a `List`, a `Set` or an array can be subscribed more than one time. Today, the second subscription throws an exception.
- The null rules apply to a blocking call. An empty `Mono<T>` that feeds a non-null `T` is a compile error, as for `Optional<T>`. Today, the target gets `null`.
- The reactor modules work if reactor-core is not on the annotation processor path, as the manual shows it.

## Capabilities

### Modified Capabilities

- `reactor-containers`: subscriptions, absence of a blocking result, and the processor path.

## Impact

- `reactor`, `reactor-blocking`: strategies and code snippets.
- **BREAKING**: a `Mono<T>` for a non-null `T` with `reactor-blocking` needs a `@Nullable` target or a `defaultValue`.
