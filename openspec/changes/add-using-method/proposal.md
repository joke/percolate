# Proposal

## Why

Percolate selects a conversion method by its types. If the source and the target have the same type, it never calls a method, so `String upper(String s)` has no effect. If two methods have the same types, the mapper does not compile after `select-by-cost-only`. In both cases the author needs a way to name the method.

## What Changes

- `@Map` gets the member `using`, for example `@Map(target = "name", source = "p.name", using = "upper")`.
- The named method always supplies the value. This is not a preference that a cheaper route can win against.
- The name can be a method of the mapper itself, an inherited method or a method of a used type.
- Percolate still converts the source before the call and the result after the call, if necessary.
- `defaultValue`, `format` and `zone` apply to the argument of the method.
- For a list, the author names a method that converts the list. There is no `using` for each element.
- An incorrect name, incorrect types and conflicts with `constant` or a nested target are compile errors at the `using` value.
- **BREAKING** (SPI): `CallableMethods` gets a query by name. Only a class that implements this interface must change.

## Capabilities

### New Capabilities

- `explicit-conversion-method`: the declaration, the candidates, the argument and the errors of `using`.

### Modified Capabilities

- `callable-method-discovery`: a query by name.
- `graph-expansion`: the self-call rule for the argument of a named method.
- `realisation-validation`: the cycle check for the argument of a named method.
- `user-manual`: the documentation of `using`.

## Impact

- `annotations`: `@Map`.
- `spi`: `CallableMethods`.
- `strategies-builtin`: `MapDirectiveReader` and one new strategy.
- `processor`: the index of callable methods, the self-call rule, the cycle check and the text of diagnostics.
- Existing mappers do not change.
- This change depends on `select-by-cost-only` and `make-nullness-explicit`, and it replaces the branch `add-explicit-conversion-method` from July.
