# Proposal

## Why

A generated mapper is a plain class. A dependency injection (DI) framework does not find it, so the user must write a factory method or a producer for each mapper. This change lets the generated class carry the annotations of the DI framework. It is also the foundation for a later change in which one mapper uses the methods of a different mapper.

## What Changes

- Add the compiler option `percolate.component.model`. It selects the DI framework for all mappers in the compilation.
- Add five component models: `default`, `spring`, `jakarta`, `javax` and `cdi`.
- Add the annotations of the selected model to the generated class and to its constructor.
- Report a compile error if the option names an unknown model, or if an annotation of the model is not on the classpath.
- Add a manual page for dependency injection, and add the option to the compile-time switches reference.

If the option is not set, the generated source does not change. There is no breaking change.

These items are not in this change:

- Mappers that use other mappers, and constructor parameters.
- An injection strategy option. It has no effect until a mapper has dependencies.
- A component model for one mapper only.
- Component models from third parties.
- Tests that run a DI framework. The tests check the annotations only.
- Bindings from the mapper interface to the generated class, for example Dagger `@Binds` or a Guice module.

## Capabilities

### New Capabilities

- `component-models`: the DI frameworks that percolate supports, the annotations that each one puts on a generated mapper, and the errors for a selection that is not usable.

### Modified Capabilities

- `code-generation`: the generated class shape permits the annotations of the component model on the class and on the constructor.
- `processor-options`: the processor declares `percolate.component.model`.
- `user-manual`: the manual documents dependency injection and the new option.

## Impact

- **Code**: the `processor` module only. The code goes into the class generation packages under `processor/internal`. The graph engine, the `spi` module and the strategy modules do not change.
- **Published dependencies**: none. Percolate writes the annotations by name.
- **Test dependencies**: the `processor` module gets the Spring and CDI annotation types for its tests.
- **Users**: a project that sets the option must have the annotations of its framework on the compile classpath.
