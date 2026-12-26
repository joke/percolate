# Spec Delta

## MODIFIED Requirements

### Requirement: Container mappings use the bean-field convention

Reactive container conversions SHALL generate in both shapes: as a **bean field** of reactive type
(sourced from another bean field via `@Map`, with the per-element transform delegated to a declared
`@Map`-annotated method), and as a **direct container-return** top-level method. The direct
container-return case (`Flux<DAO> map(Flux<DTO>)`, and the builtin `List<DAO> map(Set<DTO>)`) SHALL be supported and MUST behave identically across the JDK and reactive paradigms.

#### Scenario: Reactive field conversion composes

- **WHEN** a mapper maps a target bean field of type `Flux<DAO>` from a source bean field of type `Flux<DTO>` via `@Map(target="people", source="src.people")`, with a declared element method `DAO mapOne(DTO)`
- **THEN** the generated code produces the field via `src.getPeople().map(e -> mapOne(e))` and compiles

#### Scenario: Direct container-return generates the real plan

- **WHEN** a mapper declares a direct container-return method `Flux<DAO> map(Flux<DTO>)` with a declared element method `DAO mapOne(DTO)` (and identically for the builtin `List<DAO> mapAddresses(Set<DTO>)` with `DAO mapAddress(DTO)`)
- **THEN** the generated code delegates per element to the sibling method (`flux.map(e -> mapOne(e))`; `src.stream().map(e -> mapAddress(e)).collect(...)`) — never a `return this.map(src)` self-call and never a "no plan" diagnostic

### Requirement: Reactor container family over a single shared Flux intermediate

The `reactor` module SHALL provide `Flux` and `Mono` containers as third-party SPI strategies registered with `@AutoService({ExpansionStrategy.class, SourceProjection.class})`, extending the public `Container` base. Both SHALL declare `reactor.core.publisher.Flux` as the **single shared** element-sequence intermediate. `Mono` SHALL be a presence wrapper (supplies `wrap`/`mapPresence`, omits `collect`) that projects to `Flux` (`Mono<X> → Flux<X>`), mirroring how `Optional` projects to `Stream`. The modules SHALL use only the published `spi` surface and require **no change** to `spi`, `processor`, `strategies-builtin`, or `annotations`.

#### Scenario: Flux-to-Flux element map

- **WHEN** a `Flux<DTO>` field is mapped to a `Flux<DAO>` field and a `DTO → DAO` producer is resolvable
- **THEN** the generated code transforms via `flux.map(...)`, contains no `java.util.stream.Stream`, and is produced with no modification to any engine module

#### Scenario: Mono-to-Mono element map

- **WHEN** a `Mono<DTO>` field is mapped to a `Mono<DAO>` field and a `DTO → DAO` producer is resolvable
- **THEN** the generated code transforms via `mono.map(...)`

#### Scenario: Cross-kind reactive via the shared intermediate

- **WHEN** a `Mono<DTO>` field is mapped to a `Flux<DAO>` field and a `DTO → DAO` producer is resolvable
- **THEN** the `Mono` source is opened to the shared `Flux` intermediate (`mono.flux()`) and mapped, the result staying in the reactive world without blocking

## ADDED Requirements

### Requirement: The opt-in blocking module provides the upward crossings

An opt-in `reactor-blocking` Gradle module SHALL provide the upward async→sync crossings — `block`
(`Mono<T>→T`), `blockOptional` (`Mono<T>→Optional<T>`), `single().block` (`Flux<T>→T`),
`collectList().block` (`Flux<T>→List<T>`), and `toStream` (`Flux<T>→Stream<T>`) — as a pure SPI plugin
(`@AutoService`, `implementation project(':spi')`, a `reactor-core` pin, no engine dependency). Each
upward edge SHALL be weighted strictly above any non-blocking alternative and SHALL use reuse-only
premises (the `unwrap` pattern) so it never mints an ever-deeper source. The boundary-direction rule SHALL
remain enforced by packaging: downward auto (`reactor`), upward only when `reactor-blocking` is on the
annotation-processor classpath.

The module SHALL additionally register the matching **blocking `SourceProjection`s** so a JDK element
transform can use a reactive source: `Flux<X> → Stream<X>` (so an element mapping can read it as a stream) and `Mono<X> → Optional<X>`. Each
view SHALL be projected **only** from a **total** upward bridge (`toStream` /
`collectList().block` for `Flux`, `blockOptional` for `Mono`), never from a partial one (`block`,
`single().block`). A view only adds a type that the source can be read as; the value of that type
SHALL still be given by the existing weighted reuse-only bridge, so no eager block is invented and
no non-blocking alternative is out-priced. These views SHALL ship **only** in `reactor-blocking`: they
cannot live in non-blocking `reactor` (which would make upward element crossings auto-discoverable) nor
in a JDK container (which names no reactive kind), so packaging continues to enforce the
boundary-direction rule.

#### Scenario: Upward crossing is satisfied only with the blocking module present

- **WHEN** a `Mono<DTO>` field maps to a plain `DAO` field and both `reactor` and `reactor-blocking` are on the annotation-processor classpath
- **THEN** the engine makes the upward crossing via the weighted blocking strategy (e.g. `.block()` before the element transform), and the same mapper with only `reactor` present still reports "no producer"

#### Scenario: Reactive element transform into a JDK container generates

- **WHEN** `List<DAO> map(Flux<DTO> src)` (param-direct) is compiled with both `reactor` and `reactor-blocking` present and the mapper declares `DAO mapOne(DTO)`
- **THEN** with the view `Flux<X> → Stream<X>` the engine generates `src.toStream().map(this::mapOne).collect(...)` — so the element transform applies

#### Scenario: A view is projected only from a total bridge

- **WHEN** the `reactor-blocking` projections are inspected
- **THEN** `Flux<X> → Stream<X>` and `Mono<X> → Optional<X>` are contributed (from `toStream`/`collectList().block` and `blockOptional`), and no view is contributed by the partial `block` / `single().block` bridges

#### Scenario: Blocking never out-prices a non-blocking alternative

- **WHEN** a demand can be satisfied either by staying reactive (a non-blocking path) or by an upward blocking crossing — e.g. `Mono<DAO> map(Mono<DTO>)` where lazy `mono.map(f)` competes with eager `Mono.just(f(mono.block()))`
- **THEN** the non-blocking (lazy) path is always selected, because every blocking edge is weighted strictly higher — a correctness property (deferred vs blocks-at-assembly), not a style one

#### Scenario: Blocking is not auto-invented and does not self-bridge

- **WHEN** `reactor-blocking` is present and an upward crossing is demanded at a method return root
- **THEN** the blocking strategy (not a `this.m(...)` self-call) is selected, confirming the self-call rule lets the high-weight blocking path surface rather than being masked

### Requirement: Flux is its own intermediate

Because `Flux`'s own type IS the shared intermediate, the `Flux` container SHALL compose element maps and cross-kind reactive conversions without minting a degenerate identity self-loop operation (`Flux<X> ← Flux<X>`), and expansion SHALL terminate.

#### Scenario: Flux source maps its elements directly

- **WHEN** the engine asks how a `Flux<X>` source becomes a `Flux<Y>` target
- **THEN** it binds `A := X` directly without an intermediate projection/iterate step, emits no `Flux<X> ← Flux<X>` identity self-loop, and the expansion terminates

## REMOVED Requirements

### Requirement: Opt-in blocking module ships (upward async-to-sync crossings)
**Reason**: Replaced by "The opt-in blocking module provides the upward crossings", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: kind-equals-intermediate composition for Flux
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "Flux is its own intermediate".
