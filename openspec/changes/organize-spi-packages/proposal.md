# Proposal

> Planned as the last change for the SPI before 2.0.0, because the other changes add and remove types. There is no design yet.

## Why

All 56 types of the SPI are in one package, so an author cannot see which of them belong to a role. The built-in extensions are in `io.github.joke.percolate.spi.builtins`, which looks like a part of the SPI, but is a different artifact. Some Javadoc names internal changes and classes that no longer exist. A move of types after 2.0.0 would be a breaking change again.

## What Changes

- **BREAKING** The types of the SPI get packages by their purpose, for example for conversions, containers, types, generated code and annotations. The final list depends on the types that the other changes leave.
- **BREAKING** The built-in extensions get a package outside of `io.github.joke.percolate.spi`.
- The Javadoc of the SPI contains no names of internal changes or design decisions, and describes only what an author needs.
- `SwitchStyle` moves to the built-in conversions that use it, because no other code does.

Not in this change:

- A published test kit for authors of extensions. It is useful, but it needs a design of its own, and it can be added after 2.0.0 without a break.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `expansion-strategy-spi`: the packages of the SPI.
- `builtin-strategy-unit-tests`: the packages of the built-in extensions and their specs.
- `module-boundaries`: the rules that contain a package name.
- `internal-javadoc-policy`: the Javadoc of the SPI has no reference to an internal change.

## Impact

- Each import of the SPI in all modules, in the examples of the manual and in third-party extensions. The logic does not change.
- `architecture-tests`: the package names in the rules.
- The migration page gets a table of old and new packages.
