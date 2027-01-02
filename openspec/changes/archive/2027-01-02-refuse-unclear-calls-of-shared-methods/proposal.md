# Proposal

## Why

A type that percolate calls can inherit one method from two super-types. Percolate takes the declaration of the super-type whose name is first in the alphabet. If the declarations give the parameters different names or a different `@Ambient`, the names of the super-types decide which value each parameter gets, and there is no message:

```java
interface I1 { Box box(String width, String height); }
interface I2 { Box box(String height, String width); }
interface Service extends I1, I2 {}

@Map(target = "box", using = "box") Parcel map(String width, String height);
```

This generates `service.box(width, height)`. If the two interfaces exchange their names, it generates `service.box(height, width)`. The same occurs with `@Ambient("a")` in one declaration and `@Ambient("b")` in the other one: percolate passes a different ambient value. With `@OnlyByName` in only one declaration, one order of the names compiles and the other one fails.

No value satisfies both declarations, so percolate must not select one.

## What Changes

- **BREAKING**: If the declarations of a method that percolate can call have a different `@Ambient` at a parameter, or a different `@OnlyByName`, this is a compile error, also if no mapping calls the method. This is the rule that exists for the abstract methods of a mapper.
- **BREAKING**: If the declarations have different parameter names, a call that selects its arguments by name (`using` without `source`) is refused, and the error names the cause. Each other call of the method works as today, because the names have no effect there.
- **BREAKING (SPI)**: `MethodCandidate` says why the names of its parameters cannot be used. Until now, only the engine knew this for a class file without parameter names.

Not in this change:

- A mark for modifiability at the result of a called method, see the change `agree-result-marks-of-called-methods`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `callable-method-discovery`: a new requirement, all declarations of a called method have the same annotations of percolate. `MethodCandidate` gets one field.
- `explicit-conversion-method`: a new requirement, a call by name needs one name for each parameter.

## Impact

- `spi`: `MethodCandidate`.
- `processor`: `CallableMethodFilter`, `CallParameters`, the new `CalledDeclarations`, `IndexCallableMethods`, `DiscoverCallableMethodsStage`, `MapperContext`, `ArgumentRefusals`, and the classes that create it.
- `strategies-builtin`: compile tests. `MethodCallBridge` does not change.
- The manual: `conversion-methods.adoc`, the page about ambient parameters, the page about used mappers, and the table for the SPI in `migration.adoc`.
