# Container Codegen SPI Spec

## Purpose

The container-codegen SPI is the strategy-supplied seam through which a developer adds container support (`List`/`Set`/array/`Optional`, and developer `Flux`/`Mono`/custom) by writing **one class per container**: its `ExpansionStrategy` rules and its code snippets. The composer owns only structure (the recursive walk of the plan) and obtains every container `CodeBlock` from the handle of the rule. A rule with a scoped premise weaves its handle around the rendered lambda, and a wrap or unwrap handle renders inline. So adding a container needs no engine or composer change. Code generation is a pure function of the plan.

## Requirements

### Requirement: Container-codegen handle family

The percolate-spi module SHALL define a `Codegen` marker and a **single** container codegen handle
exposing the kind-local operations a container can supply, each optional: `iterate`
(`Cont<E> → Stream<E>`), `collect` (`Stream<E> → Cont<E>`, which gets the type of the target), `wrap` (`E → Cont<E>`), `unwrap`
(`Cont<E> → E`, total, with a `NULLABLE` result), and the same-kind scope-owning `mapPresence` (`Cont<A> → Cont<B>`, for a
presence wrapper). There SHALL be no separate sequence/presence handle split (`ContainerCodegen` and
`WrapperCodegen` are unified into one). The paradigm-generic element `map`/`flatMap` is **not** a
container handle method — it is the generic stream strategy's `ScopeCodegen`. A rule with
a scoped premise weaves its handle around the rendered lambda; `iterate`/`collect`/`wrap`/`unwrap`
render inline. The composer obtains every container `CodeBlock` from a handle and contains no literal
container syntax.

Any handle implementation whose rendered `CodeBlock` **chains a call onto its operand** (i.e. its
format string appends `.methodName(...)` after the spliced-in operand, such as `iterate`'s
`stream()`/`collect`'s `collect(...)`/`mapPresence`'s `map(...)`) SHALL prefix that call's leading `.`
with JavaPoet's `$Z` (zero-width space) wrap marker, so that a long fluent pipeline composed from
multiple handles' snippets wraps gracefully at call boundaries instead of rendering as one unbroken
line. This applies uniformly to every first-party handle (built-in containers, `reactor`,
`reactor-blocking`) and is the expected convention for any third-party handle implementation. This is a
textual convention on the snippet's own format string — it does not change any handle method's
signature, and a handle that supplies no chain-shaped snippet (e.g. `wrap`'s `$T.of($L)`, which
prepends rather than appends) is unaffected.

#### Scenario: One handle family, optional operations
- **WHEN** the container codegen handle is inspected
- **THEN** it exposes `iterate`/`collect`/`wrap`/`unwrap`/`mapPresence` as optional providers on one
  type, with no `ContainerCodegen`-vs-`WrapperCodegen` split and no element `map`/`flatMap` method

#### Scenario: A sequence handle supplies stream snippets
- **WHEN** the composer renders a sequence container hop
- **THEN** the `iterate`/`collect` `CodeBlock`s originate from that container's handle, not the composer

#### Scenario: A wrapper handle supplies presence snippets
- **WHEN** the composer renders an `Optional` hop
- **THEN** the `wrap`/`unwrap`/`mapPresence` `CodeBlock`s originate from that container's handle, and
  it provides no `collect`

#### Scenario: A chain-shaped handle snippet carries a wrap point
- **WHEN** a first-party handle's `iterate`, `collect`, or `mapPresence` snippet is inspected
- **THEN** its format string carries a `$Z` immediately before the chained call's leading `.`, so the
  rendered text is unaffected below JavaPoet's column limit and wraps at that `.` above it

#### Scenario: An array needs the type of the target
- **WHEN** the array container closes a stream for a `String[]` target
- **THEN** its snippet gets the type of the target and makes a `String[]`

### Requirement: A single Container base; kind is emergent

The percolate-spi module SHALL define one abstract `Container` base (implementing `ExpansionStrategy`
and `SourceProjection`) that lets a developer declare a container in **one class** by supplying its type predicate
(`matches`), its element extractor (`element`), and the optional kind-local operation snippets it
supports. Container **kind is emergent from which operations are present** — a container that supplies
`collect` is a sequence; one that omits `collect` (supplying `wrap`/`unwrap`/`mapPresence`) is a
presence wrapper. There SHALL be no `SequenceContainer`/`WrapperContainer` type distinction.

#### Scenario: A developer adds a container with one class
- **WHEN** a developer writes a class extending `Container` implementing `matches`, `element`, and the
  operation snippets it supports, annotated `@AutoService`
- **THEN** the processor discovers it via `ServiceLoader` and uses it for matching and codegen, with no
  change to the composer, the engine, or any built-in

#### Scenario: Absence of collect makes a wrapper
- **WHEN** a `Container` supplies no `collect`
- **THEN** the engine treats it as a presence wrapper (no stream-collapse into it), and supplies its
  `wrap`/`unwrap`/`mapPresence` for a goal that needs them

### Requirement: Built-in containers are the first customers of the SPI

The built-in List, Set, array, and Optional containers SHALL be implemented as `ListContainer`,
`SetContainer`, `ArrayContainer`, and `OptionalContainer` on the **single** `Container` base a
developer uses, with no privileged internal path: sequences supply `iterate`/`collect` (the JDK
collection sequences `ListContainer`/`SetContainer` additionally supply a singleton `wrap` via
`List.of`/`Set.of`, while `ArrayContainer` supplies none — arrays have no synchronous singleton wrap);
`OptionalContainer` supplies `wrap`/`unwrap`/`mapPresence`, and no `iterate` and no `collect`.

#### Scenario: List and Optional are expressed on the same base
- **WHEN** `ListContainer` and `OptionalContainer` are inspected
- **THEN** both extend the one `Container` base; `ListContainer` supplies `collect`, `OptionalContainer`
  does not, and neither is distinguishable in shape from a developer-authored container

### Requirement: Container codegen handles attach to rules

Container codegen handles (per-paradigm snippet providers) SHALL attach to the container `Rule`: the handle of a rule
with a scoped premise weaves the container call around the rendered lambda; the handle of a wrap or unwrap rule renders
inline like any scalar codegen. The composer obtains every container `CodeBlock` from a handle and owns only the
recursive plan walk — adding a container still requires no engine or composer change.

#### Scenario: Handle weaves around the lambda
- **WHEN** the composer renders a container rule with a scoped premise
- **THEN** it obtains the container snippet from the handle of the rule and inserts the rendered plan of the premise as
  the lambda body

#### Scenario: One class per container still suffices
- **WHEN** a developer adds support for a new container type
- **THEN** one class provides both candidacy and the codegen handle, with no composer modification

#### Scenario: Nested containers nest lambdas
- **WHEN** the target is `List<List<B>>` from `List<List<A>>`
- **THEN** the body of the chosen lambda contains another lambda
