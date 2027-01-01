# Proposal

## Why

Two supertypes of a mapper can declare the same method. If only one of them marks the result or a parameter as unmodifiable, percolate takes the declaration of the supertype whose name is first in the alphabet, and it gives no message:

```java
interface I1 { @Unmodifiable List<String> map(List<String> titles); }
interface I2 { List<String> map(List<String> titles); }

@Mapper interface M extends I1, I2 {}
```

This mapper returns a list that cannot be changed. If the two interfaces exchange their names, the list can be changed. A mark at a parameter has a similar effect: with `@Unmodifiable` at the result of both methods and at the parameter of only one of them, one order of the names returns the list of the caller, and the other order returns a copy. Such a silent wrong result must not be in 2.0.0.

## What Changes

- **BREAKING**: If two supertypes declare one method with different marks for modifiability, this is a compile error. It applies to the result, to each parameter, and to each part of their types, such as the inner list in `List<@Unmodifiable List<A>>`.
- The error has its own text, which names the modifiability. Its solution is the one of the other conflicts: declare the method in the mapper.
- The rule "a mark never causes an error" gets this one exception.
- `@Modifiable` and no mark stay equal.

Not in this change:

- The methods of a type in `uses`. A mark still selects no method there.
- A mapper, or an interface between, that declares the method again. Its declaration is then the only one, as today.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `mapper-discovery`: a new requirement, different marks for modifiability are a conflict of two declarations. The requirement about one method from two super-types names this error.
- `collection-modifiability`: a mark causes no error, except for this conflict.

## Impact

- `processor`: `SharedSignatures`, `DiscoverAbstractMethodsStage` and their specs.
- `strategies-builtin`: compile tests, and one sentence in `collections.adoc`.
- The manual: `mapper-structure.adoc` and one row of the table in `migration.adoc`.
- No change of the SPI.
