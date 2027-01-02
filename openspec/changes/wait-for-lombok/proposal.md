# Proposal

## Why

Lombok adds members to classes that already exist. If percolate runs before Lombok is done, such a class has fewer properties, and nothing shows that they are missing. Percolate waits for a later round only if a mapper fails. A mapper that succeeds too early is wrong, and there is no message:

```java
public class Target {
    public void setName(String name) { ... }
    @Setter private String surname;
}

@MapAll(source = "source")
Target map(Source source);   // percolate before Lombok: surname is never set
```

The manual says to put Lombok before percolate. This is not sufficient. Lombok adds the methods of a `@Delegate` field one round later than all others. If one of two `@MapAll` sources gets its getter from `@Delegate`, percolate takes the value of the other source in both orders. With a handwritten getter, the same mapper is an error.

Both cases were run with Lombok 1.18.46 and JDK 25. Such a silent wrong result must not be in 2.0.0.

## What Changes

- If Lombok runs in the compilation and a class of the compilation uses it, percolate generates its mappers only after Lombok is done.
- The order of percolate and Lombok on the processor path has no effect on the result. Two rare cases, in which another processor generates mappers or Lombok classes, are documented limits.
- The manual no longer says to put Lombok first.
- The specification of the rounds says again what the code does. It still describes an older version, in which percolate gave a mapper without a solution back to its base class.

Not in this change:

- Other processors that change existing classes. Lombok is the only common one that we know. A processor that creates new classes, such as Immutables, already works in both orders, because a missing class is an error that makes percolate wait.
- A check that a class did not change after its mapper was generated.
- A role of the SPI for such processors.
- Annotations on generated code, such as the `@AnnotateWith` of MapStruct. This comes after 2.0.0.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `processor`: a new requirement, percolate waits for Lombok. The requirements about `MapperStep` and about the deferral of a mapper say when a mapper runs.
- `user-manual`: the page about changes says that the order of Lombok has no effect, and names the limits.
- `module-boundaries`: the detection of Lombok is a third reader of annotations outside the engine.

## Impact

- `processor`: `MapperStep`, `PercolateProcessor`, `ProcessorModule` and two new classes. No stage, no strategy and no part of the search changes.
- `architecture-tests`: the rule about raw annotations permits the package of the detection of Lombok.
- `strategies-builtin`: compile tests with the real Lombok, and three pages of the manual.
- No change of the SPI and of the annotations.
- A build that uses Lombok runs the same number of rounds before percolate generates. A build without Lombok does not change.
