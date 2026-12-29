# spi

The published contract for authors of percolate extensions. An extension is a class that percolate finds with the JDK
`ServiceLoader` on the annotation processor classpath. It is registered one time, with
`@AutoService(Extension.class)`, and can have more than one role. The built-ins use the same interfaces.

| Role | What an implementation says |
|---|---|
| `Conversion` | how a plain value becomes a different one |
| `Construction` | how a type is built |
| `Accessor` | what a segment of a source path gives |
| `Sequence`, `Presence` | a container type: any number of elements, or one value or none |
| `TextForm` | what the text of a type is |
| `DirectiveReader` | what an annotation declares, through `DirectiveSink` |
| `RuleStrategy` | which rule of any kind reaches a goal (advanced) |

An extension asks its questions about types through `ResolveCtx`.

The [page for extension authors](src/docs/extending.adoc), also in the
[manual](https://joke.github.io/percolate/), explains the model with compiled examples.

## Dependency

An extension needs only `spi` at compile time. It depends on the JDK and on the relocated `javapoet`, because
`io.github.joke.percolate.lib.javapoet.CodeBlock` is part of the contract. It does not depend on `annotations` or
`processor`.

```groovy
implementation platform('io.github.joke.percolate:bom:<version>')
implementation 'io.github.joke.percolate:spi'
```

`spi` is a published, versioned contract. A change to it is either a non-breaking addition or comes with a breaking
version.
