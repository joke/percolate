# spi

Defines the strategy-author surface for percolate: `Bridge`, `SourceStep`, `GroupTarget`, plus value types (`Step`, `BridgeStep`, `Slot`, `GroupBuild`, `ElementSeed`), codegen abstractions (`EdgeCodegen`, `GroupCodegen`, `Receiver`, `ThisReceiver`, `VarNames`, `IncomingValues`), and utilities (`Containers`, `Weights`).

The module depends only on the JDK and the relocated `javapoet` (`io.github.joke.percolate.lib.javapoet.CodeBlock` is part of the strategy contract). It does NOT depend on `annotations` or `processor`.

Third-party strategy authors need only this module at compile time:

```groovy
implementation 'io.github.joke.percolate:spi'
```

## The weight decides

Percolate compares the weights of all routes and uses the lowest sum. This is the only way to state a preference. The
order in which strategies are asked has no effect, and two equal routes are a compile error for the user.

- Use the constants of `Weights`. One conversion step weighs `STEP`.
- Add `TIE_BREAK` to the worse one of two routes that need the same number of steps. It never makes a longer route win.
- A strategy does not know if a method belongs to the mapper or to a used type. The engine adds this preference.

## Named methods

With `@Map(using = "...")` the author names the conversion method. `Goal.using()` gives the name, and
`CallableMethods.named(name)` gives each method with it. A `DirectiveReader` publishes the name with
`DirectiveSink.using(...)`.

## Nullness

A `TypeUse` is a type with its nullness, and with a `TypeUse` for each type argument or array component. `Nullability`
has two values: `NON_NULL` and `NULLABLE`. The processor decides what code without null marking means
(`percolate.nullness.default`), so a strategy never sees a third state. A strategy declares a `TypeUse` for each port and
for its result. The engine connects a value to a port only if `ResolveCtx.fits` accepts it, and a result to a demand only
if `ResolveCtx.isAssignable` accepts it. `NULLABLE` does not fit `NON_NULL`, and type arguments must have the same
nullness.

- Read a type at the element that declares it, with `ResolveCtx.typeUse(type, declaration)`.
- The source can be a subtype of the type that you need. `ResolveCtx.asSuper` reads it as its supertype.
- If the content of your container is never null, declare its type with a service `NonNullContent`.
- Declare a result that can be null as `NULLABLE`. Do not generate a check that throws.
- `ProduceDemand.source()` gives the `TypeUse` of the one source of the demand. Use it to decide what to offer. The
  engine still connects each port.
- An `Accessor` needs no code for a nullable parent. The base reads the member only if the parent is present.
- To convert a value only if it is present, offer an operation with `ChildScopeSpec.withOwnerBinding`. Its content has the
  bindings of the target, and its element is the value that is present.
- If a demand is a contradiction, return a refusal. `ProduceDemand.declaredTarget()` gives the words for the target.

## Specs

Strategy specs need no shared type substrate: `spi`'s `testFixtures` export **no** javac-backed
(`JavacTask`/`Types`/`Elements`) type at all. The former real-javac `ResolveCtx` substrates — `HarnessResolveCtx`,
`TypeUniverse`, and the per-spec `PrivateTypeUniverse` — have all been deleted (changes `type-query-seam`,
`cutover-strategies-to-mock-seam`, and `dissolve-private-type-universe`). A unit spec drives its subject against a
mocked seam (`ResolveCtx ctx = Mock()`), stubbing the type questions it asks; a genuinely compiler-backed
`TypeMirror` (e.g. JavaPoet's `TypeName.get(mirror)` rendering) is exercised by the compile-based feature-e2e layer
instead.

From this change forward, `spi` is a published contract. Changes to it are either non-breaking additions or breaking version bumps.
