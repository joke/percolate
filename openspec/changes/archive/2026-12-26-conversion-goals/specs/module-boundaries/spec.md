# Spec Delta

## MODIFIED Requirements

### Requirement: Strategies stay myopic

An `ExpansionStrategy` implementation SHALL NOT depend on the engine's internal packages, SHALL NOT receive or
traverse the goal table, and SHALL NOT read a candidate snapshot. A strategy decides locally from its `Goal` and its
`ResolveCtx` and returns its answers as plain data. Returning a **refusal** is returning data and SHALL NOT be
treated as a side effect; a strategy SHALL NOT emit a diagnostic, write to the `Messager`, or mutate any shared
state.

A `DirectiveReader` is explicitly **not** myopic in the same sense — it sees a whole mapper method — but it SHALL
likewise depend on no engine internal package and SHALL communicate only through its `DirectiveSink`.

#### Scenario: A strategy reaches no engine internal
- **WHEN** the architecture test analyses the strategy modules
- **THEN** no strategy class depends on an engine internal package

#### Scenario: A strategy emits no diagnostic
- **WHEN** the architecture test analyses the strategy modules
- **THEN** no strategy class depends on the `Messager` or on the processor's diagnostic types

#### Scenario: A reader reaches no engine internal
- **WHEN** the architecture test analyses the directive readers
- **THEN** no reader depends on an engine internal package, and each communicates only through its sink

### Requirement: javax.lang.model.util (Types/Elements) is confined to the type-boundary packages

The architecture suite SHALL enforce that `javax.lang.model.util.Types` and `javax.lang.model.util.Elements`
— the two compiler-service classes that need a live compile environment to answer — are depended on **only**
by the enumerated type-boundary regions:

- the bare `io.github.joke.percolate.processor` package (the Dagger wiring — `ProcessorModule`/`MapperStep`
  and their generated `*_Factory`/`DaggerProcessorComponent` siblings, which mention `Types`/`Elements` in
  constructor/field types purely as DI plumbing),
- `processor.internal.stages.expand` (the type-query seam implementation, `CompileResolveCtx`),
- `processor.internal.stages.discover` (the discovery adapter),
- `processor.internal.stages.generate` (codegen emission),
- `processor.nullability` (the nullability resolver), and
- the `io.github.joke.percolate.spi.ResolveCtx` interface itself, which declares `types()`/`elements()` so
  that a real-javac production implementation (`CompileResolveCtx`) can answer every seam question by
  delegating through them; strategy and engine *production* code never calls them, and no test now
  constructs a `ResolveCtx` over a `Types`/`Elements` pair (`ResolveCtxBuilder` is deleted and the
  `strategies-builtin` unit specs mock the seam).

This is deliberately narrower than a blanket ban on all of `javax.lang.model` (which would also outlaw
holding `TypeMirror`/`TypeElement`/`Element` values as opaque pass-through tokens everywhere — the design
this rule protects): only the two compiler-**service** classes are confined; a `TypeMirror` or `Element`
value may be held, typed, and passed by any engine or strategy class, so long as no `Types`/`Elements`
method is invoked outside the boundary. Everywhere else — the engine graph/stages/plan-extraction, the
strategies (`strategies-builtin`, `reactor`, `reactor-blocking`),
asks its type questions through the `ResolveCtx` seam instead. A newly introduced `Types`/`Elements`
dependency outside the enumerated boundary SHALL fail the build.

#### Scenario: Engine and strategies depend on no Types/Elements
- **WHEN** the architecture suite analyses the engine graph/stages/plan packages (outside the enumerated
  boundary sub-packages) and every strategy module
- **THEN** none of them depends on `javax.lang.model.util.Types` or `javax.lang.model.util.Elements`; type
  questions are routed through the `ResolveCtx` seam

#### Scenario: The boundary packages and ResolveCtx may depend on Types/Elements
- **WHEN** the architecture suite analyses the bare `processor` package, the seam implementation, the
  discovery adapter, the codegen-emit package, the nullability resolver, and the `ResolveCtx` interface
- **THEN** their dependency on `javax.lang.model.util.Types`/`Elements` is permitted

#### Scenario: A new leak outside the boundary fails the build
- **WHEN** a class outside the enumerated boundary is given a new dependency on `javax.lang.model.util.Types` or `Elements`
- **THEN** the architecture suite fails, flagging the out-of-boundary dependency
