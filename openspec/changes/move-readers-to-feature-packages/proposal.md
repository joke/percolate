# Proposal

## Why

The capability `builtin-strategy-unit-tests` requires a package of its own for each built-in feature. Only a class that more than one feature uses, and the reader of `@Map`, can stay in the package `io.github.joke.percolate.builtins` itself. Four readers are there and serve one feature each: `IgnoreDirectiveReader`, `UnmappedDirectiveReader`, `MapAllDirectiveReader` and `ReverseDirectiveReader`.

The errors of percolate can contain the names of these classes, and 2.0.0 moves all built-in extensions to a new package already. So the time for a correction is before the release.

## What Changes

- The four readers move into a package for their feature, together with their specs.
- Nothing else changes: no behaviour, no text, no annotation and no part of the SPI.

Not in this change:

- The texts of `BindReversal` that propose an own `@Map`. The change `reverse-branches-and-fills` decided that such texts of the engine are correct.
- A check in the build that no reader is in the root package.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

None. The requirement exists, and the code does not fulfil it. So `.openspec.yaml` has `skip_specs: true`.

## Impact

- `strategies-builtin`: four classes and four specs get a new package.
- A file in `META-INF/services` of a third party that names one of the four classes must change. This is improbable, because these classes are not an API.
