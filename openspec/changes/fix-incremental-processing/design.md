# Design

## Context

See proposal.md for the motivation. JavaPoet gives the originating elements of a `TypeSpec` to the `Filer`. `AssembleMapperType` adds none. `GraphDumpWriter` already gives the mapper type to `Filer.createResource`.

## Goals / Non-Goals

**Goals:**

- Obey the contract of the `isolating` category.
- Find a regression in the usual test suite.

**Non-Goals:**

- A change of the category to `aggregating`.
- A Gradle TestKit suite in this repository.

## Decisions

### D1: The type builder declares the mapper type

`AssembleMapperType` calls `addOriginatingElement(mapperType)` on the type builder.

```mermaid
flowchart LR
    M["@Mapper type"] -->|originating element| T[TypeSpec]
    T -->|JavaFile.writeTo| F[Filer]
    F --> G[Gradle maps the generated class to one source file]
```

The alternative is to call `Filer.createSourceFile` directly. This was rejected because it copies work that JavaPoet already does.

### D2: A test filer records the elements

A compile test uses a `Filer` that records the originating elements and delegates to the real one. This test is fast and does not need a Gradle process. A manual Gradle run proves the end result one time.

The alternative is Gradle TestKit. This was rejected because it adds a slow test and a new test dependency for one line of production code.

## Risks / Trade-offs

- [After the fix, Gradle keeps generated classes that it always rebuilt before. A hidden dependency on an unrelated type could then give an old class.] → The processor reads only types that are reachable from the mapper type. Gradle also recompiles a class when a type that it refers to changes. The manual Gradle run includes a change to a bean type.

## Verification: Gradle proof (2026-12-22)

Gradle 9.6.1, JDK 25.0.2, the built `1.4.0-SNAPSHOT` jars on the `annotationProcessor` path, build cache off. The
project had four source files: `CMapper`, `Source`, `Target` and `Unrelated`. After the first compilation, `Target`
changed from a constructor to a setter. `compileJava --info` then reported:

```
Task ':compileJava' is not up-to-date because:
  Input property 'stableSources' file .../src/main/java/demo/Target.java has changed.
...
Incremental compilation of 3 classes completed in 0.16 secs.
```

The output had no `Full recompilation is required` message. The generated method changed from
`return new Target(in.getName());` to `return assembleTarget(in.getName());`, where the new helper calls
`setName`.
