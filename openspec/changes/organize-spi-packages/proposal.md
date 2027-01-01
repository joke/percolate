# Proposal

> Planned as the last change for the SPI before 2.0.0, because the other changes add and remove types.

## Why

All 55 types of the SPI are in one package, so an author cannot see which of them belong to a role. The built-in extensions are in `io.github.joke.percolate.spi.builtins`, which looks like a part of the SPI, but is a different artifact. Some Javadoc names internal changes, design decisions and parts of the engine that an author cannot see. A move of types after 2.0.0 would be a breaking change again.

## What Changes

- **BREAKING** The types of the SPI get packages by their purpose: `accessor`, `code`, `construction`, `container`, `conversion`, `directive`, `method` and `type`. The types that more than one role uses, such as `Extension` and `ResolveCtx`, stay in `io.github.joke.percolate.spi`.
- **BREAKING** The built-in extensions move to `io.github.joke.percolate.builtins`, outside of the SPI. An error that names a built-in extension shows the new name.
- **BREAKING** `SwitchStyle` moves to the built-in extensions that use it, because no other code does.
- The Javadoc of the SPI contains no names of internal changes or design decisions, and describes only what an author needs.
- The architecture rule for the SPI applies to its subpackages, too.

The registration does not change: the service is still `io.github.joke.percolate.spi.Extension`.

Not in this change:

- A published test kit for authors of extensions. It is useful, but it needs a design of its own, and it can be added after 2.0.0 without a break.
- A change of a method or a constant of the SPI.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `expansion-strategy-spi`: the packages of the SPI.
- `module-boundaries`: the rule for the SPI applies to its subpackages, and the built-in extensions are outside of the SPI.
- `internal-javadoc-policy`: the Javadoc of the SPI has no reference to an internal change.
- `builtin-strategy-unit-tests`: the packages of the built-in extensions and their specs.
- `source-path-resolution`: the package of the three built-in accessors.
- `callable-method-discovery`: the package of the types for methods.
- `directive-reading`: the package of `DirectiveReader`.
- `nullability`: the package of `Nullability`.
- `user-manual`: the page for authors and the migration page show the packages.

## Impact

- Each import of the SPI in all modules, in the examples of the manual and in third-party extensions: about 800 files in this repository. The logic does not change.
- `architecture-tests`: the package names in the rules, and their fixtures.
- The migration page gets a table of the packages.
