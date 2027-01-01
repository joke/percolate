# Proposal

## Why

A type that percolate calls can inherit one method from two super-types. If only one declaration marks a part of the result as unmodifiable, the names of the super-types decide if percolate trusts this mark:

```java
interface I1 { Set<@Unmodifiable List<String>> read(Box box); }
interface I2 { Set<List<String>> read(Box box); }
interface Service extends I1, I2 {}

record Target(List<@Unmodifiable List<String>> rows) {}
```

If `read` feeds `rows`, this order passes the inner lists on without a copy, because `I1` promises that they never change. `I2` does not promise it, so a caller can get inner lists that change. If the two interfaces exchange their names, percolate copies and wraps each inner list. There is no message in both cases.

The fix needs a new field in `MethodCandidate`, which is a class of the SPI. It is cheaper before the release of 2.0.0 than after it.

## What Changes

- If the declarations of a called method have different marks at a part of the result, percolate trusts none of them: it copies this part, so that the target gets exactly what its own mark asks for.
- This is no error and no warning, and a mark still selects no method.
- **BREAKING (SPI)**: `MethodCandidate` has the type of the result with its nullness and its marks. A strategy that calls a method uses this value and does not read the declaration.

Not in this change:

- The mark of the result itself. Percolate uses the result of a method of the author as it is, with each mark.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `collection-modifiability`: a new requirement, different marks at a part of the result of a called method.
- `callable-method-discovery`: `MethodCandidate` gives the type of the result. Until now, a requirement excluded this field.

## Impact

- `spi`: `MethodCandidate`.
- `processor`: `CallParameters` or a class beside it, `IndexCallableMethods`, and the places that read the result of a candidate: `PropertyTypes` and `GapText`.
- `strategies-builtin`: `MethodCallBridge`, compile tests, and one sentence in `collections.adoc`.
- The manual: `extending.adoc` and the table for the SPI in `migration.adoc`.
