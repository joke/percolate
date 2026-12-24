# Proposal

## Why

Percolate reads only a part of the nullness that an author declares. A value that can be `null` can thus get to a non-null target without an error. This change corrects how percolate **reads** nullness, before `element-nullness` changes how nullness goes through elements. Both changes must be complete before the release of 2.0.0.

These cases were tested with the current processor:

| Case | Result today |
|---|---|
| An additional `@Nullable` annotation in `percolate.nullable.annotations` that is permitted on a method, but not on a type | the option has no effect, and the target gets `null` |
| `@NonNull` in code without null marking | ignored |
| A `@Nullable` value for a target without null marking | the target gets `null`, and no error is reported |
| `@Nullable` in a compiled class, on JDK 17 and 21 | invisible, and the target gets `null` |

The last case also applies to an unchanged class of the same module in an incremental Gradle build.

## What Changes

**Two states**

- **BREAKING**: a value is nullable or it is not. The third state "unknown" is removed. JSpecify calls the nullness of a type without a mark and without an annotation "unspecified", and it does not say how a tool must use it. Generated code must decide, so the author selects the meaning with a compiler option.
- **BREAKING**: by default, unspecified means non-null. A `@Nullable` value or an `Optional<T>` for a target without null marking is thus a compile error. The generated code of a mapper without annotations does not change, except for an `Optional<T>` that feeds a `T`.

**Annotations**

- `@NonNull` of JSpecify has an effect.
- Additional annotations for "nullable" and for "non-null" can be declared. They work on a type, a method, a field and a parameter. An annotation on a method, a field or a parameter describes the value itself, and not its elements.
- Older annotations that mark a package or a class are not supported.

**Compiler options**

All options for nullness have one prefix:

| Option | Value | Default |
|---|---|---|
| `percolate.nullness.annotations.nullable` | additional annotations for "nullable" | none |
| `percolate.nullness.annotations.nonnull` | additional annotations for "non-null" | none |
| `percolate.nullness.default` | `nonnull` or `nullable`: the meaning of "unspecified" | `nonnull` |
| `percolate.nullness.unreadable` | `error` or `ignore`: the reaction to hidden annotations | `error` |

- **BREAKING**: `percolate.nullable.annotations` is renamed to `percolate.nullness.annotations.nullable`. The old name has no effect, and the compiler gives a warning for it.

**Hidden annotations**

- **BREAKING**: if the compiler hides the `@Nullable` annotations of a compiled class that a mapper reads, percolate reports a compile error. The error names the class and the solution. An option permits the author to accept the risk.
- A compiled class that contains no such annotation never causes this error.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `nullability`: the two states, the order of the rules for one position, the additional annotations, and hidden annotations.
- `processor-options`: the four options.
- `graph-expansion`: a result and a demand have no unknown nullness.
- `container-expansion`: the unwrapping of an `Optional` and the elements of a collection in code without null marking.
- `expansion-strategy-spi`: the nullness of an element type.
- `null-marking`: the nullness of a package without an effective mark.
- `user-manual`: the options, the rules for code without null marking, and the migration.

## Impact

- `spi`: `Nullability` has two constants. `UNKNOWN` and `join` are removed. **Authors of strategies are affected.**
- `processor`: the resolver, its annotations, the options, and a check for hidden annotations in `ExpandStage`, `MapperStep` and `PercolateProcessor`.
- `annotations`: one small class that shows if the compiler hides annotations.
- `strategies-builtin`, `reactor`: only comments and unit specs that name `UNKNOWN`.
- Users without null marking: some mappers stop compiling. The migration page lists them.
- Users with JDK 17 to 24: a mapper that reads a compiled class with `@Nullable` needs one compiler argument.

## Not in this change

- The nullness of the elements of a **source**, for example `List<@Nullable String>`. `element-nullness` contains it.
- With `percolate.nullness.default=nullable`, an element without an annotation is nullable. Until `element-nullness` is complete, a `Flux` without null marking is then a compile error, and `T` to `List<T>` can be ambiguous. The default value `nonnull` does not have these limits.
