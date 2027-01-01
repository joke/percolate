# Proposal

## Why

Two supertypes of a mapper can declare the same method. Percolate then generates it one time, and the declarations must say the same. But the comparison ignores what an option or a branch becomes in a reverse. If only this is different, percolate takes the declaration of the supertype whose name is first in the alphabet, and it gives no message.

This also occurs with the built-in annotations. Here both supertypes have the same `@MapEnum`, but the reader knows the constants of the source only in the second one:

```java
interface I1<S, T> { @MapEnum(source = "A", target = "X") T map(S s); }
interface I2       { @MapEnum(source = "A", target = "X") F map(E s); }

@Mapper interface M extends I1<E, F>, I2 { @Reverse E back(F f); }
```

This mapper fails, because `@MapEnum` of `I1` cannot be reversed. If the two interfaces exchange their names, the same mapper compiles. With the reader of a third party, both can compile and generate different code.

## What Changes

- Two inherited declarations are different if an option or a branch has a different reverse: a different replacement, a different reason, or a statement in only one of them.
- They are also different if only the slot of an option is different, because the slot decides which derived option an own one replaces.
- They are also different if only one of them has a declaration that a reader rejects (design D3).
- The result is the error that exists today: the method is declared by two supertypes with different mapping declarations, and the author declares it in the mapper.

Not in this change:

- A new text for the error.
- A way for the reader of `@MapEnum` to see the types that a mapper gives to the type variables of a supertype.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `directive-reading`: the reverse of an option or a branch is a part of the declaration that percolate compares.

## Impact

- `processor`: `SharedSignatures` and its spec.
- `strategies-builtin`: compile tests only.
- The manual: one row of the table in the migration page.
- No change of the SPI.
