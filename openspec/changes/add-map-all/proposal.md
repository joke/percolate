# Proposal

## Why

Percolate needs one `@Map` line for each property, also if the source and the target have the same name. In the tests and examples of this repository, 210 of 308 counted lines have the same last name on both sides. Such lines hide the few lines that say something. MapStruct maps equal names without a declaration.

Percolate must not lose its guarantee for this: if a target gets a new property and nothing supplies it, the mapper does not compile.

## What Changes

- The new repeatable annotation `@MapAll(target = "...", source = "...")` supplies each open property of a target from the property of the source that has the same name. It means the same as the `@Map` lines that it replaces.
- A `@Map` or an `@Unset` for a property wins over `@MapAll`. A property that no source has stays a compile error, as it is today.
- A method can have more than one `@MapAll`, for example one for each parameter. If two of them can supply the same open property, this is a compile error. Percolate never decides by the order or by the type. A `@Map` or an `@Unset` for the property resolves it.
- `source` can be left out if the method has exactly one parameter without `@Ambient`.
- `@MapAll` fills one level. A nested object needs a conversion method or its own `@MapAll`.
- A `@MapAll` without an effect is a compile error.
- **BREAKING** (SPI): `DirectiveSink` gets an abstract method for this declaration. Only a class that implements this interface must change.

Not in this change:

- An error for a property of the source that nothing reads. MapStruct has `unmappedSourcePolicy` for this. It is a change of its own, because it must also work for mappers without `@MapAll`.
- A list of excluded names in `@MapAll`. It can follow without a break.
- Rules that change a name, such as a prefix.

## Capabilities

### New Capabilities

- `equal-name-mapping`: what `@MapAll` supplies, which declaration wins, duplicates between sources, and the errors.

### Modified Capabilities

- `target-construction`: a property can also get its supply from a mapping of equal names.
- `directive-reading`: the list of built-in readers and the entries of the sink.
- `behaviour-matrix`: rows for `@MapAll`.
- `user-manual`: a page for `@MapAll`, and the pages that say that percolate never maps by name.

## Impact

- `annotations`: `@MapAll` and its container.
- `spi`: one new method in `DirectiveSink`.
- `strategies-builtin`: one reader.
- `processor`: the discovery of declarations and the resolution of names. The search for conversions, the costs and the generated code do not change.
- Mappers without `@MapAll` do not change. There is no new dependency.
