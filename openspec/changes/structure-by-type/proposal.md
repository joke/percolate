# Proposal

**Order: 3 of 8, after `conversion-goals`.** This is the change that makes the behaviour coherent for a developer.

## Why

Today, routes with different meanings compete by cost: map each element, wrap, flatten, call a method, go through text. A cheaper route with a different meaning can win, and a new helper method can change a different mapping. If the correct route is not possible, the solver takes the next one: `[[1], [2, 3]]` becomes `[[1, 2, 3]]`. A weight cannot say "never".

## What Changes

- The types of a source and a target decide the structure of a mapping, in a fixed order of cases. Cost selects only between chains of conversions for two plain values.
- **BREAKING**: a sequence is always mapped element by element. Percolate does not flatten: `List<List<A>>` to `List<B>` needs a method.
- **BREAKING**: `List<A>` to `List<List<A>>` gives one inner list for each element. Today it gives one inner list with all elements.
- **BREAKING**: a sequence never becomes one value, also not `Flux<T>` to `Mono<T>` with `single()`. Your own method can do this.
- **BREAKING**: a `Mono<A>` for a `Flux<B>` is refused, as an `Optional<A>` for a `List<B>`.
- **BREAKING**: a value that can be `null` is refused for a non-null sequence. Today the result is an empty sequence. An empty `Optional` is refused already.
- **BREAKING**: a method for equal types is not called automatically, also not for a container. `add-using-method` gives the way to name it.
- **BREAKING**: a built-in chain never passes through a `String`.
- A `defaultValue` applies after the conversion. It never changes a value that is present.
- Percolate calls a generated method for its own pair of types or for a subtype, and not as a shortcut between built-in conversions. Methods that compile alone also compile together.
- **BREAKING** (SPI): a rule states its kind. `Container` becomes two explicit kinds, presence and sequence. The weights for containers and methods disappear.

## Capabilities

### New Capabilities

- `mapping-structure`: the cases, their order, and what each of them does.

### Modified Capabilities

- `container-expansion`: requirements for flattening and for the competition of routes disappear.
- `container-codegen-spi`: two kinds of container.
- `expansion-strategy-spi`: the kind of a rule; weights only for conversions; no `SourceProjection`.
- `default-values`: a default applies after the conversion.
- `plan-extraction`: cost selects only between rules with the same meaning.
- `reactor-containers`: no reduction of a `Flux` to one value.
- `user-manual`: the structure rule, collections, and the migration.

## Impact

- `processor`: one unit that selects the case for a goal.
- `spi`, `strategies-builtin`, `reactor`, `reactor-blocking`: the kinds of rules and containers.
- The manual: `toAllTags` and `toRoster` become methods that the author writes.
- The behaviour matrix: most rows with a present outcome lose it.
