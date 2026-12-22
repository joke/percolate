# Proposal

## Why

A mapper can call only its own methods. If `OrderMapper` needs a `CustomerView`, the author must repeat the mapping of `CustomerMapper` or inherit from it. The component models that now exist also have little value until a generated mapper has a dependency to inject.

## What Changes

- Add `uses` to `@Mapper`: `@Mapper(uses = {CustomerMapper.class, DateHelper.class})`. A used type can be a different mapper or a handwritten class.
- The accessible instance methods of a used type become conversion methods of the mapper.
- The methods of the mapper itself have precedence over an identical signature in a used type. The order of `uses` decides between used types.
- The generated class gets one constructor parameter and one field for each used type.
- The `default` model also generates a constructor without parameters, which creates the used types with `new`.
- Cyclic `uses` declarations, and used types that percolate cannot use, are compile errors.

A mapper without `uses` generates the same source as today. There is no breaking change.

These items are not in this change:

- A factory or a registry for mappers, and shared instances in the `default` model.
- Selection of a conversion method by name or by qualifier.
- `uses` for all mappers at the same time, for example through a shared configuration.
- Static methods of a used type.
- A call with a subtype of the parameter type of a conversion method. Percolate does not do this for the methods of the mapper itself either.

## Capabilities

### New Capabilities

- `used-mappers`: the `uses` declaration, the methods that it contributes, their precedence, and the diagnostics for a declaration that is not usable.

### Modified Capabilities

- `callable-method-discovery`: the index also contains the methods of used types, with a receiver that refers to a field.
- `component-models`: each model defines the constructors of a mapper that has used types.
- `code-generation`: the generated class can have constructor parameters, instance fields and a second constructor.
- `graph-expansion`: a refusal for a method of a used type is reported at the mapper type.
- `user-manual`: the manual documents used mappers and the constructor of each component model.

## Impact

- **Depends on**: `resolve-generic-signatures`, for the call target with a receiver and for generic base mappers. `fix-incremental-processing` is recommended before this change.
- **Code**: `annotations` gets the `uses` member. Discovery and class generation change in `processor`. The graph engine, the `spi` module and the strategies do not change, except for the position of one refusal.
- **Published dependencies**: none.
