# Proposal

## Why

Percolate generates only the methods without a body. A mapping annotation on a method with a body, such as a `default` method, has no effect today, and percolate says nothing. The author then believes that the annotation works. Release 2.0.0 refuses other declarations without an effect, so this gap closes before that release.

## What Changes

- **BREAKING**: a mapping annotation (`@Map`, `@MapEnum`, `@MapSubtype`, `@Unset`, or an annotation of a third-party reader) on a method of the mapper with a body is a compile error at that method.
- The error applies to `default`, concrete, `static` and `private` methods, and to the methods with a body that the mapper inherits.
- `@Ambient` on a parameter of such a method stays allowed, because percolate reads it when it calls the method.
- The manual states the rule, and the migration page names the break.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `mapper-discovery`: a mapping declaration on a method with a body is refused.
- `directive-reading`: a reader is also called for the methods with a body.
- `user-manual`: the manual documents the rule and the migration.

## Impact

- `processor`: one new stage in the discovery part of the pipeline.
- `spi`: no change of a signature. A reader is called for more methods than before.
- Mappers with an annotation that was ignored stop to compile. The author removes the annotation, or declares the method without a body.
