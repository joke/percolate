# Proposal

**Order: 4 of 8, after `structure-by-type`.**

## Why

A misspelled property, a forgotten constructor parameter and a private constructor all give the same message about "no producer in the graph", at the mapper type and without the name of the method. Of 1,777 errors for a property in the review, 1,552 had this text. The reason is that names are resolved by the search for conversions.

In addition, the declarations select how a target is built. One more `@Map` can change a builder into a constructor call, and with it the defaults of other properties. A forgotten property is an error for a record and silent for a bean or a builder.

## What Changes

- Percolate resolves all names before the search: each source path, each target path, each enum constant. All errors of a mapper appear in one compilation, with the method and the declaration.
- **BREAKING**: a property of a target without a supply is an error for each kind of class. The new annotation `@Unset("version")` states that the default of the class stays.
- **BREAKING**: the class decides how it is built: its builder, the canonical constructor of a record, its only constructor together with setters for the rest, or its setters. The declarations have no effect on this.
- **BREAKING**: `percolate.construction.preference` is removed.
- **BREAKING**: contradictions are errors: a target together with a part of it, a path into a sequence, a `@MapEnum` that has no effect or names an unknown constant.
- The texts use only the words property, source, target, method and parameter. They propose a similar name.

## Capabilities

### New Capabilities

- `binding-tree`: how names are resolved, which declarations are contradictions, and how errors are reported.
- `target-construction`: how a class is built, and when a mapping is complete.

### Modified Capabilities

- `builder-assembly`, `setter-assembly`: they no longer compete with other forms.
- `processor-options`: `construction.preference` is removed.
- `enum-conversion`: the check of `@MapEnum`.
- `builtin-strategy-unit-tests`: the specs for the forms of construction.
- `user-manual`: construction, `@Unset` and the migration.

## Impact

- `annotations`: `@Unset`.
- `processor`: a phase between the discovery and the search.
- `spi`: a question that gives the shape of a target type. It replaces the competition of the assembly strategies.
- `strategies-builtin`: the assemblies and the readers.
- Mappers of beans and builders that forget a property do not compile until the author adds `@Map` or `@Unset`.

Not included: `@MapAll` for equal names. It needs only the lists of properties of this change and can follow without a break. The name `@Map` stays.
