# Design

## Context

- `structure-by-type` adds a matrix with compiled and executed mappers to both modules. This change removes the rest of its present outcomes.
- The strategies use class literals such as `Flux.class`. Reactor-core is only a compile dependency of the modules, because the consumer has its own version. The processor path of a consumer thus does not contain it.

## Goals / Non-Goals

**Goals:**
- Correct results for each subscription, and the null rules without an exception for reactive types.

**Non-Goals:**
- New conversions, back pressure, schedulers.
- A dependency on reactor-core for the processor path.

## Decisions

### D1. Class names in place of class literals

The strategies name reactive types with a `ClassName` and compare types through the type seam. Alternative: tell the consumer to add reactor-core to the processor path. Rejected: it is easy to forget, and the version could be different from the one of the consumer.

### D2. A collection is a source that can be read again

`Flux.fromIterable(list)` for a `Collection`, and `Flux.fromArray(array)` for an array. `Flux.fromStream` stays only for a `Stream` source, which can be read only one time by its nature.

If a conversion of elements is necessary, it runs in the `Flux`, after the source was opened: `Flux.fromIterable(list).map(...)`. The conversion then also runs for each subscription.

### D3. A Mono that is blocked can be absent

`Mono` is a presence type. "Value or `null`" of `Mono` in `reactor-blocking` is `block()`, which gives `null` for an empty `Mono`. The case for absence of `mapping-structure` then applies without a special rule.

## Risks / Trade-offs

- [The present blocking mappers do not compile] → The error names the solutions, and the migration page has one row for it.

## Corrections during the implementation

The plan was written before `conversion-goals`, `structure-by-type`, `binding-tree` and `accessible-members`.

| Plan | State of the code before this change | Proof |
|---|---|---|
| D1 (class names) | Done in `structure-by-type`: no class literal of Reactor in the production code. | `ProcessorPathSpec` and `BlockingProcessorPathSpec` compile and run mappers with a processor path without reactor-core. With `ClassName.get(Flux.class)` put back in `FluxContainer`, `ProcessorPathSpec` fails. |
| D2 (a collection is read again) | Open: each collection and array gave a `Flux.fromStream`. | The rows "gives each subscriber" of `ReactorMatrixSpec`. |
| D3 (a blocked `Mono` can be absent) | Done in `structure-by-type` as the rule of the case "present" of `BlockingMono`, not as `Presence.valueOrNull`: that method belongs to the container of the module `reactor`, which must not block. | The rows of an empty `Mono` of `BlockingMatrixSpec`. |

## Decisions during the implementation

- D2: the SPI gets `Sequence.read(sequence, type, ctx)`: a target sequence can read a source into its own intermediate type. `Flux` reads an array with `fromArray` and each `java.util.Collection` with `fromIterable`. `SequenceMapping` stays the only strategy, and it knows no reactive type. A `Stream` and a third-party sequence that is not a `Collection` are opened with their own `open`, so their `Flux` permits one subscription. Alternative: `Flux.fromStream` with a supplier for them. Rejected: no built-in type needs it.
- D2, corrected in the verification: `Flux` read each `Iterable` at first. A third-party `Sequence` can be an `Iterable` of a different type than its elements, such as a table that iterates its rows. Its mapper compiled before this change and then gave invalid code. Only the sequence knows how its elements are read. For a `Collection`, the contract of the JDK states it.
- D3: a presence inside a `Mono` is flattened into an `Optional` in `BlockingMono`, as `PresentValue` does it for an `Optional`. Before, `Mono<Optional<A>>` for `Optional<B>` was refused, against "each case applies without an exception".
- A flattened presence value of a different presence type is adopted before the mapping. Before, `Optional<Mono<A>>` for `Mono<B>` gave code that did not compile. This also occurs without Reactor for a third-party presence type, so the correction is in `PresentValue`.
- `MapperRunner` also runs a `default` method of the mapper, and it can be given its compiler. `PercolateCompiler.compileIsolated` runs the processor in a class loader of its own.
- The workaround of `spi/build.gradle`, reactor-core on the processor path of its tests, is removed.

## Changed tests

| Spec | Change | Class |
|---|---|---|
| `ElementNullnessSpec` of `reactor` | three expected texts are `Flux.fromIterable(s)` with `map` on the `Flux` | announced (D2) |
| `ReactorContainerEndToEndSpec` | a `List` enters a `Flux` with `fromIterable` | announced (D2) |
| `SequenceMappingSpec` | the mapping asks the target to read; the code gets an `Opening` | same meaning |
| `BlockingMonoSpec` | one more question about the value of the `Mono` | same meaning |

No matrix row has an outcome for today.

## Blocking with `reactor-blocking`

Decision: keep the behaviour. The user opted in to blocking with this module, each pair below is refused without it, and the manual warns. The engine is not changed. A strategy is myopic: the rule that blocks cannot see that a `Mono` or `Flux` wraps its result.

A direct pair never blocks when the mapper method is called, also not with the module and also not as a property: `Flux<A>` to `Flux<B>`, `Mono<A>` to `Mono<B>`, and `Flux<A>` to a `Mono` of a `List`, `Set` or array with elements that are not `@Nullable`.

A reactive target blocks when the mapper method is called if only a value that is made first gives it. Known cases:

| Source | Target |
|---|---|
| `Flux<A>` | `Mono<Optional<List<B>>>` |
| `Flux<A>` | `Mono<List<@Nullable B>>`, also with the same element, because a `Flux` cannot contain `null` and `collectList` is thus not used |
| `List<Flux<A>>` | `Mono<List<List<B>>>` |
| `List<Mono<A>>` | `Mono<List<@Nullable B>>` |
| `Optional<Mono<A>>` | `Mono<Optional<B>>` |
| `Mono<A>`, `Mono<List<A>>` | `@Nullable Flux<B>` |

A `@Nullable Flux<A>` for a `Mono<List<B>>` blocks while the `Mono` is subscribed, in the function of `map`.

Each of these mappers blocked in the same way before this change. The code differs only where a `Flux` now reads a collection with `fromIterable` (D2).

## Known defects that this change does not touch

- A `defaultValue` has no effect on a target that is a presence type, such as an `Optional` for an `Optional` or a `Mono` for a `Mono`, and no error. It belongs to `remaining-fixes`.
- A copy of a container changes its static type, so that a mapping between containers that differ only in the nullness inside can give invalid code, such as `@Nullable List<List<@Nullable A>>` to `@Nullable List<@Nullable List<@Nullable A>>`.
- A third-party presence type with an `Optional` as its content gives invalid code for a `Mono` target, because `Mono.justOrEmpty` takes the `Optional` as the value.

## Result

`./gradlew check --no-configuration-cache` passes. PIT: `reactor`, `reactor-blocking`, `spi` and `strategies-builtin` have 100 % line coverage, mutation coverage and test strength; `processor`, which this change does not touch, has 99 %, 95 % and 96 %.
