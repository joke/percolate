# Spec Delta

## ADDED Requirements

### Requirement: ExpansionStrategy has two questions and no priority

`ExpansionStrategy` SHALL declare exactly two methods, `expand(ProduceDemand, ResolveCtx)` and `descend(DescendDemand, ResolveCtx)`. Both SHALL return `Stream<Offer>` and SHALL be empty by default. A strategy SHALL override exactly one of them, decide only from its demand, and not read the graph. A strategy SHALL state a preference only as the weight of its own Operation.

#### Scenario: ExpansionStrategy with no match returns empty
- **WHEN** an implementor decides nothing applies to the demand
- **THEN** the overridden method returns `Stream.empty()` and does not throw

#### Scenario: A strategy overrides exactly one method
- **WHEN** a producer strategy and an accessor strategy are inspected
- **THEN** the producer overrides `expand`, the accessor overrides `descend`, and each leaves the other method empty

#### Scenario: No priority exists
- **WHEN** the interface is inspected
- **THEN** it declares no `priority()` method

#### Scenario: Both questions carry the same answer shape
- **WHEN** the two method signatures are compared
- **THEN** both return `Stream<Offer>`, so an accessor can refuse through the same channel as a producer

### Requirement: Strategies are discovered through one ServiceLoader call

Percolate SHALL discover all strategies, built-in and third-party, with one `ServiceLoader<ExpansionStrategy>` call, and SHALL provide them as one unmodifiable `@Singleton` list. A built-in strategy SHALL register with `@AutoService(ExpansionStrategy.class)`. The `processor` module SHALL declare `strategies-builtin` as `runtimeOnly`.

#### Scenario: built-ins are annotated AutoService(ExpansionStrategy)
- **WHEN** the source of any built-in strategy is inspected
- **THEN** the class carries `@AutoService(ExpansionStrategy.class)`

#### Scenario: User strategy registered via META-INF/services is discovered
- **WHEN** a JAR on the annotation-processor classpath registers a user class for `ExpansionStrategy` in `META-INF/services`
- **THEN** the provided list contains the user class

#### Scenario: ServiceLoader is invoked once via the singleton provider
- **WHEN** the provider is consulted for more than one mapper
- **THEN** `ServiceLoader.load(ExpansionStrategy.class, ...)` is invoked exactly once and its result is shared

#### Scenario: Processor declares strategies-builtin as runtimeOnly
- **WHEN** `processor/build.gradle` is inspected
- **THEN** it declares `runtimeOnly project(':strategies-builtin')`, and no `compile`, `implementation` or `api` configuration mentions `:strategies-builtin`

### Requirement: The order of the strategies has no effect on the plan

The strategy list SHALL be sorted by the ascending class name, so that the output is repeatable. The order SHALL NOT have an effect on the selected plan, and no kind of strategy SHALL run before a different kind.

#### Scenario: Provided strategy list is one sorted list
- **WHEN** Dagger provides the `List<ExpansionStrategy>` for a round
- **THEN** the list contains every registered strategy, sorted by ascending `getClass().getName()`

#### Scenario: A reversed list gives the same code
- **WHEN** a mapper is compiled with the list in the opposite order
- **THEN** the generated code is identical

### Requirement: A weight leaves room between two steps

`Weights.STEP` SHALL equal `1000`, and each other step constant SHALL be a multiple of it. `Weights.TIE_BREAK` SHALL equal `10`. A strategy SHALL add it to the worse one of two routes that need the same number of steps. It SHALL NOT make a longer route win.

#### Scenario: A tie-break does not cause a detour
- **WHEN** a route of one step carries one `TIE_BREAK` and a different route has two steps
- **THEN** the route of one step wins

### Requirement: A strategy can ask for one argument

`Port.argument(type, nullness)` SHALL create a sub-target port for the one value that a binding gives to an Operation, for example the source of a binding with a `defaultValue`. The engine SHALL NOT show the name of the argument in a diagnostic, and the declared children of a demand SHALL NOT contain it.

#### Scenario: The argument is not a declared child
- **WHEN** a binding declares a `defaultValue` for a target without children
- **THEN** the demand for the target has no declared children

## MODIFIED Requirements

### Requirement: Weights.METHOD constant

The percolate-spi module SHALL expose a constant `METHOD` on `io.github.joke.percolate.spi.Weights`, the weight of a call of a method that the author wrote. `Weights.METHOD` SHALL equal `Weights.STEP - Weights.TIE_BREAK`, so such a method wins over one built-in conversion step and never over a shorter route.

#### Scenario: Weights.METHOD exists and is positive
- **WHEN** the source of `Weights` is inspected
- **THEN** the class declares a public static final int `METHOD`
- **AND** `Weights.METHOD > 0`

#### Scenario: A method wins over a built-in conversion
- **WHEN** a mapper has `default LocalDateTime own(Instant i)`, and an `Instant` source feeds a `LocalDateTime` slot
- **THEN** the generated code calls `own`

### Requirement: Weights.CONTAINER constant

The percolate-spi module SHALL expose a constant `CONTAINER` (a positive `int`) on `io.github.joke.percolate.spi.Weights` representing the base cost of a container-shaped hop. `Weights.CONTAINER` SHALL equal two steps, so it is heavier than `Weights.STEP` and `Weights.METHOD` and cheaper than `Weights.EXPENSIVE` (three steps). The container built-in strategies (`OptionalContainer`, `ListContainer`, `SetContainer`, `ArrayContainer` — extending the single `Container` base, with `CollectionContainer` as a shared collection base) SHALL use this constant as the base `weight` of the container `OperationSpec`s they emit.

#### Scenario: Weights.CONTAINER exists and is positive
- **WHEN** the source of `Weights` is inspected
- **THEN** the class declares a public static final int `CONTAINER`
- **AND** `Weights.CONTAINER > 0`

#### Scenario: Weights.CONTAINER value
- **WHEN** `Weights.CONTAINER` is read
- **THEN** the value is `2000`

## REMOVED Requirements

### Requirement: ExpansionStrategy interface
**Reason**: `priority()` was a hidden preference outside the cost.
**Migration**: Remove the override of `priority()` and give the Operation a weight. See "ExpansionStrategy has two questions and no priority".

### Requirement: Strategy registration via ServiceLoader and AutoService
**Reason**: The list was sorted by `priority()`, which no longer exists.
**Migration**: See "Strategies are discovered through one ServiceLoader call" and "The order of the strategies has no effect on the plan". The registration of a strategy does not change.
