# Proposal

## Why

A conversion method can return a `@Nullable` result. When this result goes into a non-null slot, the generated code has no guard, and the bean silently holds `null`. The `nullability` spec already requires a guard for each crossing from `NULLABLE` to `NON_NULL`. Used mappers make conversion methods more common, so the gap now has more effect.

## What Changes

- **BREAKING** (behaviour): a `@Nullable` result that goes into a non-null slot gets a guard. The generated mapper throws instead of passing `null` on.
- A `defaultValue` applies to a `@Nullable` conversion result. Today this is a compile error.
- A conversion method with a non-null result wins over one with a `@Nullable` result for a non-null slot. Today the declaration order can decide.
- **BREAKING** (behaviour): in a list or a `Flux` of non-null elements, a `null` conversion result is left out. Today the list contains `null`, and the `Flux` fails.
- A list that permits `null` elements keeps them, and an `Optional` still becomes empty.
- **BREAKING** (SPI): `ProduceDemand` gets a method that gives the nullness of an element type. Strategies that only read the demand need no change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `graph-expansion`: a nullable result cannot directly satisfy a non-null demand.
- `nullability`: the guard also applies to a produced value.
- `default-values`: a default also applies to a nullable conversion result.
- `expansion-strategy-spi`: the crossing also accepts a produced value, and the produce demand gives the nullness of an element type.
- `container-expansion`: an element mapping honours the nullness of the target element.
- `user-manual`: the nullness page documents conversion results and elements.

## Impact

- `processor`: the landing of operations and the produce demand.
- `spi`: `ProduceDemand` and `Container`.
- `strategies-builtin`: `NullnessCrossing` and `StreamMap`.
- Depends on `bind-only-the-declared-source` and `refuse-endless-self-calls`. Without the second change, some mappers that work today start to call themselves without an end.
- Users: a mapper that passes `null` into a non-null slot today changes its behaviour. This fits the next major release.
