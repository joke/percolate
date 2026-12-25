# Spec Delta

## MODIFIED Requirements

### Requirement: DiscoverCallableMethodsStage exists and runs after MapperShape discovery

The processor SHALL define a stage `DiscoverCallableMethodsStage` in package `io.github.joke.percolate.processor.stages.discover` that consumes the discovered `@Mapper` `TypeElement` (already available via `MapperContext.getMapperType()`) and produces a `CallableMethods` instance, attached to the per-mapper context.

`DiscoverCallableMethodsStage` SHALL run before `ExpandStage` so the `CallableMethods` index is available to expansion phases via `ResolveCtx`. The stage SHALL be `@Inject`-constructed via Lombok `@RequiredArgsConstructor(onConstructor_ = @Inject)`.

`DiscoverCallableMethodsStage` SHALL NOT expand any goal (no goal exists yet at this stage's runtime).

#### Scenario: Stage is wired into the pipeline before ExpandStage
- **WHEN** the pipeline's stage list is inspected
- **THEN** `DiscoverCallableMethodsStage` appears before `ExpandStage` and after the mapper-shape discovery stages
- **AND** the stage is `@Inject`-constructed via Lombok

#### Scenario: Stage produces a CallableMethods instance attached to MapperContext
- **WHEN** `DiscoverCallableMethodsStage.run(ctx)` completes
- **THEN** the produced `CallableMethods` instance is reachable from `ctx` (and therefore from any `ResolveCtx` derived from it)

### Requirement: Multi-parameter methods are filtered

`DiscoverCallableMethodsStage` SHALL keep only methods whose **non-ambient** declared-parameter count is
**exactly one**: a method qualifies iff `getParameters().size() - <count of parameters annotated @Ambient> == 1`.
Any method with zero non-ambient parameters, or with more than one, SHALL be excluded. `@Ambient` parameters
SHALL NOT participate in this decision — they are sourced by name from an enclosing scope's named inputs
rather than from the mapped value, so a method carrying them is still structurally a one-input bridge (`MethodCallBridge` consumes
only single-mapped-parameter candidates; see `ambient-parameters` and expansion-strategy-spi).

The former deferral of multi-parameter methods to a future multi-argument assembly strategy (an
`AssemblyStrategy` analogous to `ConstructorCall` but over a callable method) is **withdrawn**. That approach
is explicitly rejected: nested-target assembly through `ConstructorCall` plus single-argument delegation
already express multi-argument construction from mapped sources, and the remaining need — threading a value
that is not derived from the mapped object — is served by `@Ambient` without a new assembly strategy.

#### Scenario: Two-parameter method with no ambient is excluded
- **WHEN** the mapper declares `Pet adopt(Dog d, Owner o)`
- **THEN** the produced index does NOT contain a `MethodCandidate` for `adopt(Dog, Owner)`

#### Scenario: Single-parameter method is included
- **WHEN** the mapper declares `Pet adopt(Dog d)`
- **THEN** the produced index contains a `MethodCandidate` for `adopt(Dog)`

#### Scenario: Zero-parameter method is excluded
- **WHEN** the mapper declares `Pet stray()`
- **THEN** the produced index does NOT contain a `MethodCandidate` for `stray()` (its non-ambient parameter count is not exactly one)

#### Scenario: Two-parameter method with one ambient is included
- **WHEN** the mapper declares `default Price mapPrice(Integer taxFactor, @Ambient Order order)`
- **THEN** the produced index contains a `MethodCandidate` for it, because its non-ambient parameter count is exactly one

#### Scenario: Several ambients still leave one mapped parameter
- **WHEN** the mapper declares `default Price mapPrice(Integer taxFactor, @Ambient Order order, @Ambient Locale locale)`
- **THEN** the produced index contains a `MethodCandidate` for it

#### Scenario: An all-ambient method is excluded
- **WHEN** the mapper declares `default Price mapPrice(@Ambient Order order)`
- **THEN** the produced index does NOT contain a `MethodCandidate` for it, because its non-ambient parameter count is zero

#### Scenario: Two mapped parameters plus an ambient is excluded
- **WHEN** the mapper declares `default Price mapPrice(Integer taxFactor, Integer discount, @Ambient Order order)`
- **THEN** the produced index does NOT contain a `MethodCandidate` for it, because its non-ambient parameter count is two

### Requirement: MethodCandidate is the nullability source for callable methods

`MethodCandidate.method` SHALL be the authoritative source for callable-method nullability derivation. When `MethodCallBridge` produces a callable-method `Rule`, it SHALL state the result's `Nullability` via the type-query seam, from the resolved return type, the declared return type and the method as the scope, including the nullness of each type argument (see the `nullability` capability). No nullness field is added to `MethodCandidate`.

Parameter nullability of the callable's input is similarly derived on demand from the resolved type and the declaration of the parameter when the bridge types the rule's premise.

The `DiscoverCallableMethodsStage` stage SHALL NOT precompute, cache, or attach any `Nullability` data to the candidate index. Nullability resolution is deferred to spec-production time.

#### Scenario: MethodCandidate exposes ExecutableElement unchanged
- **WHEN** the source of `MethodCandidate` is inspected
- **THEN** it exposes exactly the two fields `method` and `receiver` plus their Lombok-generated accessors
- **AND** no `nullability` or `producedFrom` field is added

#### Scenario: Bridge derives return-type nullability from MethodCandidate.method
- **WHEN** `MethodCallBridge` produces a callable-method `Rule` for `MethodCandidate(method, receiver)`
- **THEN** the spec's output nullness is the nullness of the return position of that method, as the `nullability` capability defines it

#### Scenario: DiscoverCallableMethodsStage produces no Nullability state
- **WHEN** `DiscoverCallableMethodsStage.run(ctx)` completes
- **THEN** the produced `CallableMethods` instance carries no precomputed `Nullability` values
- **AND** no class in `processor/src/main/java/io/github/joke/percolate/processor/stages/discover/` imports `Nullability` or `NullabilityResolver`
