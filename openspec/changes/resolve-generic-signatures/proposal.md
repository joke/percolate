# Proposal

## Why

A mapper cannot use a generic base type. The `mapper-discovery` spec promises that type arguments are substituted, but the code reads the types from the method declaration and gets `T map(S)`. Tests showed two failures:

- `@Mapper interface EMapper extends BaseMapper<E1, E2> {}` does not compile. The same method, declared directly in the mapper, compiles.
- A conversion method that a mapper inherits from `Base<Customer, CustomerView>` is not found.

This change is also necessary before one mapper can use a different mapper, because shared generic base types are common there.

## What Changes

- The processor resolves each mapper method one time against the type that contains it. All later steps use the resolved parameter types, return type and exception types.
- Conversion methods from a generic base type become available.
- Generated methods have the resolved types in their signature.
- **BREAKING** (SPI): `MethodCandidate` carries a `ResolvedMethod` instead of an `ExecutableElement`.
- **BREAKING** (SPI): the call target of an `OperationSpec` is the `MethodCandidate`, with its receiver, instead of an `ExecutableElement`. The self-call rule can then see on which object a method is called.

A mapper that compiles today generates the same source.

These items are not in this change:

- Generic beans, for example the property `T getContent()` of a `Box<String>`. This is a related gap in the accessor strategies.
- Methods that declare their own type parameters, for example `<T> T map(T source)`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `mapper-discovery`: inherited abstract methods carry resolved types, and a scenario covers a mapper that has only inherited methods.
- `callable-method-discovery`: the index compares the resolved return type, and a candidate carries the resolved method.
- `expansion-strategy-spi`: the SPI gets `ResolvedMethod`, and the call target carries the receiver.
- `graph-expansion`: the self-call rule applies only to a call on the mapper itself.
- `nullability`: an annotation on the declared type or on the type argument makes a method position nullable.
- `code-generation`: generated methods use the resolved signature.
- `user-manual`: the manual documents generic base mappers.

## Impact

- **Code**: discovery, seeding, the self-call rule and class generation in `processor`; `MethodCandidate` and `OperationSpec` in `spi`; `MethodCallBridge` in `strategies-builtin`.
- **SPI users**: a strategy that calls `OperationSpec.callOf` or reads `MethodCandidate.getMethod()` needs a small change. The next release must be a major release.
- **Mapper authors**: no change is necessary.
