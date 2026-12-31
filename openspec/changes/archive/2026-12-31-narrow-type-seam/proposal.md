# Proposal

> Planned after `split-extension-roles`, `unify-code-contract` and `move-shared-decisions-into-engine`, because they removed uses of the old methods. The numbers are from 2026-12-30, commit `625e17c0`.

## Why

`ResolveCtx` has 43 methods for different purposes, and an author must know two languages for types: `TypeUse` with the nullness, and `TypeMirror` without it. The extensions ask about 150 questions with a `TypeMirror`, although they have a `TypeUse` in most cases. A lookup by name can give `null`: the built-in extensions have 30 of them, and about 20 lines only handle the `null`.

## What Changes

- **BREAKING** The methods for authors take and give `TypeUse`. A `TypeMirror` is necessary only for the text of generated code, and to read a type at a declaration of the compiler.
- **BREAKING** The comparison that ignores the nullness has a name of its own, `isAssignableType`. Today it is a second `isAssignable`, and only the type of the arguments says which one is called.
- **BREAKING** `types()` and `elements()` are removed from the interface. No strategy calls them. The engine asks a class of its own for the subtypes that it needs at four places.
- **BREAKING** `typeArgument`, `arrayType`, `isSet` and `isStream` are removed, because no production code calls them. `isList`, `isOptional` and `isCollection` are removed, because `isType` and `isAssignableToNamed` give the same answer.
- **BREAKING** The lookup of a type by its name gives an `Optional`, with its type arguments if necessary. `callableMethods()` never gives `null`.
- **BREAKING** `TextForm`, `CallableMethods.producing`, `ConversionStep.from` and the type variables of a `Member` use `TypeUse`, too.
- `ResolveCtx` consists of smaller interfaces for types, members and extensions. A strategy still gets one object.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `expansion-strategy-spi`: new requirements replace "ResolveCtx is the narrow type-query seam". "SPI package isolation" and "TypeMirror is an opaque pass-through token" change.
- `module-boundaries`: `ResolveCtx` no longer needs an exception for `Types` and `Elements`.
- `callable-method-discovery`: the query by type takes a `TypeUse`.
- `type-conversion`: the requirement for boxing names `ctx.types()`.
- `builtin-strategy-unit-tests`: the questions that a spec stubs.
- `user-manual`: the migration page shows each question that changes.

## Impact

- `spi`, and nearly each strategy and its test, because each one asks questions about types.
- `processor`: `CompileResolveCtx` implements the questions itself.
- A third-party extension must change its questions.
- The mapping does not change: no generated code and no text of an error is different.
