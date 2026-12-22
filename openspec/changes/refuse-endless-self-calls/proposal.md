# Proposal

## Why

A mapper method that maps a container can generate code that calls itself without an end. `List<B> map(List<A> source)` without a conversion from `A` to `B` compiles to `source.stream().flatMap(a -> this.map(List.of(a)).stream())`. This overflows the stack at runtime. The compiler must report the missing conversion instead.

The change `guard-nullable-results` makes this case more frequent, because it removes the direct call that wins today.

## What Changes

- The engine refuses a self-call when its argument is built again from the whole parameter, for example `List.of(a)`.
- Two or more mapper methods that call each other without an end are a compile error. An example is `Flux<B> f(Flux<A>)` with `Mono<B> m(Mono<A>)`.
- A self-call on a part of the source stays available, also when the part is unwrapped first, as in `this.map(node.getParent().orElseThrow())`.
- A self-call with an `@Ambient` parameter on a part of the source now works. Today it is refused incorrectly.
- **BREAKING** (behaviour): a mapper that compiled to endless recursion now fails to compile.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `graph-expansion`: the self-call rule covers an argument that is built from the whole parameter, and ignores ambient arguments.
- `realisation-validation`: an endless cycle between mapper methods is an error.

## Impact

- `processor`: `SelfCallConstraint`, the expansion driver and one new validation stage. The SPI does not change.
- Depends on `bind-only-the-declared-source`, because that change defines the source of each demand.
