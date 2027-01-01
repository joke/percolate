# Proposal

## Why

A type in `uses` can inherit one method from two interfaces. If only one of them marks a parameter as unmodifiable, percolate takes the declaration of the interface whose name is first in the alphabet, and it gives no message:

```java
interface I1 { Box box(@Unmodifiable List<String> titles); }
interface I2 { Box box(List<String> titles); }
interface Service extends I1, I2 {}
```

If a `Set<String>` feeds `box` with `using = "box"`, the method gets a list that refuses each change. If the two interfaces exchange their names, it gets a list that it can change. A method that changes its argument then fails at run time, and only the names decide this. It also occurs if a class and an interface declare the method, and for such a method of the mapper itself.

The same code has a second defect. If two types in `uses` inherit one method from a generic interface with different type arguments, percolate describes the parameters of both with the types of the first one:

```java
interface Base<S, T> { T conv(S source); }
interface First extends Base<Integer, Box> {}
interface Second extends Base<Long, Bag> {}
```

With `uses = {First.class, Second.class}`, the mapper fails with "no conversion from java.lang.Long". With the other order, the generated code does not compile. This came with commit `65faf18a`, which is not in a release.

## What Changes

- A mark for modifiability at a parameter of a method that percolate calls counts only if each inherited declaration of this method has it. Otherwise the parameter has no mark, and the method gets a collection that it can change. The same applies to each part of the type of the parameter.
- This is no error and no warning, and a mark still selects no method.
- Each candidate has the parameter types of the type that contains it, also if two used types inherit the same generic method.

Not in this change (both also depend on the names of the interfaces, and each one needs its own decision):

- A mark at a part of the **result** of such a method, for example `Set<@Unmodifiable List<A>>` in only one declaration.
- Different **names** of the parameters, or an `@Ambient` in only one declaration.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `collection-modifiability`: a new requirement, all declarations of a called method must have the mark of a parameter.
- `callable-method-discovery`: a new requirement, the types of the parameters belong to the type that contains the method.

## Impact

- `processor`: `CallableMethodFilter`, `IndexCallableMethods`, `CallParameters` and their specs.
- `strategies-builtin`: compile tests, and one sentence in `collections.adoc`.
- No change of the SPI.
