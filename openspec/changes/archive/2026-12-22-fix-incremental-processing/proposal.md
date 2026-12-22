# Proposal

## Why

Percolate registers as an `isolating` annotation processor in Gradle, but the generated class names no originating element. Gradle then recompiles the full source set after each change, and incremental compilation has no effect. A test with Gradle 9 gave this message:

```
Full recompilation is required because the generated type 'demo.CMapperImpl'
must have exactly one originating element, but had 0.
```

## What Changes

- Each generated mapper class names its mapper type as its one originating element.
- A test makes sure that this does not regress.

The generated source text does not change. There is no breaking change.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `processor`: each file that the processor writes names the mapper type as its one originating element.

## Impact

- **Code**: `AssembleMapperType` in the `processor` module. The debug graph output already names the mapper type.
- **Users**: incremental compilation starts to work in Gradle builds. No configuration is necessary.
- **Other changes**: `add-used-mappers` gets more value from this change, because one mapper then depends on the types of other mappers.
