# Proposal

## Why

Percolate can lose a value without a message. An abstract class has `String isOpen()`, and its builder has `isOpen(String)` and `open(String)`. Percolate then takes `open` for a method that is no property of the class, such as the `tag` of a Lombok `@Singular` field `tags`. Nothing asks for such a method, and `@MapAll` does not supply it. So this mapper compiles, and `dto.open()` is lost:

```java
public record Dto(String isOpen, String open) {}

@MapAll(source = "dto")
Person map(Dto dto);   // generates Person.builder().isOpen(dto.isOpen()).build()
```

With `boolean isOpen()`, the same mapper sets `open`. The change `share-property-names` caused the difference and accepted it. But 2.0.0 promises that percolate obeys each declaration or reports an error, so this must change before the release.

## What Changes

- A builder method `open` is a property if the class has a method `isOpen()` without parameters, independent of the result of `isOpen()`.
- `@MapAll` supplies such a property again, and a property without a supply is an error again. An author who does not want it uses `@Ignore(target = "open")`.
- A getter stays what it is: `String isOpen()` is still listed and read as `isOpen`, and never as `open`.
- A new compile test maps a generic class with a real Lombok `@Builder`. Percolate has no such test today.

Not in this change:

- `@MapAll` still does not supply a method of a builder that is no property, such as `tag`, also if the source has a property with this name. The capability `equal-name-mapping` requires this. With the level `ERROR` for the source, percolate reports the property that nothing reads.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `target-construction`: the names for which a method of a builder is a property.
- `source-path-resolution`: the scenario of a builder beside `String isOpen()` has the opposite result.
- `builder-assembly`: a generic class that gets its builder from Lombok in the same compilation.

## Impact

- `strategies-builtin`: `ExtraMethods`, its spec, `GetterNameSpec` and `SameModuleLombokSpec`.
- The manual: one list item in `target-construction.adoc`.
- No change of the SPI and of the engine.
