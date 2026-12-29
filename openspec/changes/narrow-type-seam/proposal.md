# Proposal

> Planned after `split-extension-roles` and `unify-code-contract`, because both remove uses of the old methods. There is no design yet.

## Why

`ResolveCtx` has more than 40 methods for different purposes, and an author must know two languages for types: `TypeUse` with the nullness, and `TypeMirror` without it. The strategies change from `TypeUse` to `TypeMirror` at 195 places. A lookup by name can give `null`, and 27 lines only handle this.

## What Changes

- **BREAKING** The methods for authors take and give `TypeUse`. A `TypeMirror` is necessary only for the text of generated code.
- **BREAKING** `types()` and `elements()` are removed from the interface. No strategy calls them. The engine asks its own implementation for the primitive subtypes that it needs at four places.
- **BREAKING** `typeArgument` and `arrayType` are removed, because no production code calls them.
- The lookup of a type by its name gives an `Optional`, with its type arguments if necessary. `callableMethods()` never gives `null`.
- `ResolveCtx` consists of smaller interfaces, for example for types, members, extensions and methods. A strategy still gets one object.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `expansion-strategy-spi`: the requirements "ResolveCtx is the narrow type-query seam" and "TypeMirror is an opaque pass-through token".
- `module-boundaries`: `ResolveCtx` no longer needs an exception for `Types` and `Elements`.

## Impact

- `spi`, and nearly each strategy and its test, because each one asks questions about types.
- `processor`: `CompileResolveCtx` implements the questions itself.
- Open for the design: the size of the change. It is mechanical, but it touches most test files. One module after the other is possible only if both forms exist for a time.
