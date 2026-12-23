# Proposal

## Why

Percolate adds `requireNonNull` and `orElseThrow` where the declared types contradict each other. It knows this contradiction during the compilation, but the user sees it only as an exception at run time. In other cases it throws although no contradiction exists: `null` cannot pass through a conversion to a nullable target. Release 2.0.0 is already a breaking release, so this is the time for a clear model.

## What Changes

The new rule: **percolate never generates a null check that throws.** A `null` passes through, a default replaces it, or the mapper does not compile.

- `null` passes through a conversion to a nullable target. Today the mapper throws.
- A generated method with a nullable parameter and a nullable result returns `null` for `null`. Today it throws a `NullPointerException`.
- A nullable step in a source path makes the path nullable. Today the generated code throws a `NullPointerException`.
- A `defaultValue` applies when the source of a conversion is `null`. Today this is a compile error.
- The error for a contradiction names the target and the solutions. An unrelated error does not hide it.
- **BREAKING**: a nullable source for a non-null target without a default is a compile error. Today the mapper throws at run time.
- **BREAKING**: an `Optional<T>` for a non-null `T` without a default is a compile error. Today the mapper throws for an empty value.
- **BREAKING**: a nullable conversion result for an element of a non-null list is a compile error. Today the list leaves out the element.
- **BREAKING**: `List<Optional<T>>` to `List<T>` is a compile error. Today the list leaves out the empty elements.
- **BREAKING**: an `Optional` is not a sequence any more. Thus `Optional<T>` to a list or a set needs a conversion method.
- **BREAKING** (behaviour): an `Optional<T>` for a `T` without a declared nullness gives `null` for an empty value. Today it throws. In a list, `null` is now an element. Today the list leaves it out.
- **BREAKING** (SPI): `unwrap` of a container is total, and the methods for guards are removed.

Code that contains no `@Nullable`, no null marking and no `Optional` does not change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `nullability`: no check that throws, `null` passes through, and the contradiction is an error.
- `default-values`: the default is the only crossing, and it is accepted for each source.
- `source-path-resolution`: a nullable step makes the path nullable.
- `container-expansion`: an `Optional` is not a sequence, and no element is left out.
- `plan-extraction`: nullness gives no partial operation any more.
- `graph-model`: the examples of a partial operation.
- `graph-expansion`: the binding of a null-safe mapping, its only user, and the recorded refusal.
- `expansion-strategy-spi`: the source of a demand, and the producers for nullness.
- `realisation-validation`: the nearest refusal is reported.
- `strategy-refusals`: the same rule from the view of a refusal.
- `code-generation`: the rendering of a null-safe mapping.
- `user-manual`: the nullness page and a migration section.

## Impact

- `spi`: `Nullability`, `ProduceDemand`, `ChildScopeSpec`, `Container` and `Accessor`.
- `processor`: the expansion of a null-safe mapping, the recorded refusals, their report, and the generation of method bodies.
- The graph becomes smaller. In a prototype, `TeamMapper` had 228 operations instead of 2,283.
- `strategies-builtin`: `NullnessCrossing`, `OptionalContainer`, the accessors, and one new strategy.
- `reactor` and `reactor-blocking`: conversions that use an `Optional` as a stream.
- Users: mappers with nullable sources and non-null targets, for example for database entities, must resolve each contradiction. One method for each type is usually sufficient, for example `default String required(@Nullable String s)`.
- This change depends on `associate-by-name` and `select-by-cost-only`. `add-using-method` depends on this change.
