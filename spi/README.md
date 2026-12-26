# spi

The published contract for authors of percolate strategies. A strategy is a class that percolate finds with the JDK
`ServiceLoader` on the annotation processor classpath. The built-ins use the same interfaces.

| Type | What an implementation says |
|---|---|
| `ExpansionStrategy` | how a source becomes a target (`Rule`, `Refusal`), how a class is built (`Shape`), and how a segment of a source path is read (`Read`) |
| `Accessor` | a base class for one form of accessor |
| `Sequence`, `Presence` | a container type: any number of elements, or one value or none |
| `DirectiveReader` | what an annotation declares, through `DirectiveSink` |
| `NonNullContent` | a type whose content is never `null` |

A strategy asks its questions about types through `ResolveCtx`.

The [page for strategy authors](src/docs/extending.adoc), also in the
[manual](https://joke.github.io/percolate/), explains the model with compiled examples.

## Dependency

A strategy needs only `spi` at compile time. It depends on the JDK and on the relocated `javapoet`, because
`io.github.joke.percolate.lib.javapoet.CodeBlock` is part of the contract. It does not depend on `annotations` or
`processor`.

```groovy
implementation platform('io.github.joke.percolate:bom:<version>')
implementation 'io.github.joke.percolate:spi'
```

`spi` is a published, versioned contract. A change to it is either a non-breaking addition or comes with a breaking
version.
