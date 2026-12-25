# Proposal

**Order: 8 of 8, after `remaining-fixes`.** Rewritten on 2026-12-25 for goals and for the structure rule. It needs only `structure-by-type`.

## Why

Percolate selects a conversion method by its types. If the source and the target have the same type, it uses the value and never calls a method. Since `structure-by-type`, this is also true for a container: `List<String> sorted(List<String>)` has no effect. If two methods have the same types, the mapper does not compile. In each case the author needs a way to name the method, so this change must be a part of 2.0.0.

## What Changes

- `@Map` gets the member `using`, for example `@Map(target = "name", source = "p.name", using = "upper")`.
- The named method always supplies the value. No other route can win.
- The name can be a method of the mapper itself, an inherited method or a method of a used type.
- Percolate converts the source before the call and the result after the call, if necessary, with the same cases as each other mapping.
- `defaultValue`, `format` and `zone` apply to the argument of the method.
- For a list, the author names a method that converts the list. There is no `using` for each element.
- An incorrect name, incorrect types and conflicts with `constant` or a nested target are compile errors at the declaration.
- **BREAKING** (SPI): `CallableMethods` gets a query by name. Only a class that implements this interface must change.

## Capabilities

### New Capabilities

- `explicit-conversion-method`: the declaration, the candidates, the argument, recursion and the errors of `using`.

### Modified Capabilities

- `callable-method-discovery`: a query by name.
- `user-manual`: the documentation of `using`.

## Impact

- `annotations`: `@Map`.
- `spi`: `CallableMethods`.
- `strategies-builtin`: the reader of `@Map`.
- `processor`: the binding tree, the structure of a mapping, and the texts of errors.
- Existing mappers do not change.
