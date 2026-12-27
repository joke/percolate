# Proposal

## Why

An author cannot say if a collection that percolate creates can be changed. Today the result depends on the route: a copied `List` can be changed, but one value for a `List` becomes `List.of(value)`, which throws for each change. Many authors already mark such types with `@Unmodifiable` or `@Immutable`, and percolate ignores it.

## What Changes

- Each `List`, `Set`, `Collection` and `Map` that percolate creates can be changed, unless the target says something different. This is now a guarantee. A `Set` also keeps the order of its source.
- If the target is marked as unmodifiable, percolate wraps the new collection, for example with `Collections.unmodifiableList`. It copies first, so a later change of the source has no effect.
- Percolate reads only the simple name of an annotation, from each package. `@Unmodifiable`, `@Unmutable`, `@Immutable` and `@UnmodifiableView` mean unmodifiable. `@Modifiable` and `@Mutable` mean modifiable, which is also the default.
- A source that is marked as unmodifiable is passed on to an equal type that is marked as unmodifiable, without a copy. A source with `@UnmodifiableView` is copied, because its content can change.
- The annotations never cause an error or a warning, and they never select a method. The result of a method of the author is used as it is.
- The manual describes these rules in one place, with a table.
- **BREAKING** (SPI, not in a release yet): a `Sequence` gets the complete target when it wraps one value and when it copies.

Not in this change:

- A check that an unmodifiable value does not feed a modifiable target.
- An option for more names.
- An effect on arrays, `Optional`, `Stream`, `Mono`, `Flux`, or on a target that is a class such as `ArrayList` or an interface without a wrapper such as `ConcurrentMap`.
- The support of new classes of targets for lists and sets, such as `SortedSet`.

This change needs `add-map-conversion` first.

## Capabilities

### New Capabilities

- `collection-modifiability`: which collections can be changed, the names of the annotations, where percolate reads them, and when it copies, wraps or passes on.

### Modified Capabilities

- `container-expansion`: the copy of a source has one exception, and the form of the generated code changes.
- `mapping-structure`: the exception for a value of the same type.
- `container-codegen-spi`: a sequence gets the complete target.
- `expansion-strategy-spi`: the use of a type also says if it can be changed.
- `reactor-containers`: a list inside of a `Mono` follows the same rules.
- `behaviour-matrix`: rows for the changes of a result.
- `user-manual`: the description of the rules.

## Impact

- `spi`: `TypeUse` gets one more property, and two methods of `Sequence` change.
- `processor`: the reader of a type, the key of a goal, the selection for equal types, and the casts of generated expressions.
- `strategies-builtin`, `reactor`, `reactor-blocking`: the code of each container. The strategies for `Collection` and `Map` wrap in the same way.
- The generated code of almost each mapper with a collection changes. Its values do not change, apart from the order of a `Set` and from collections that can now be changed.
- A mapper whose types already have one of these annotations gets a collection that cannot be changed. Code that changes it then throws.
- There is no new dependency, also not on a library with such annotations.
