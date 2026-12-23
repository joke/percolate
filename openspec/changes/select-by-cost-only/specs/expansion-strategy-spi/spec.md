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

## REMOVED Requirements

### Requirement: ExpansionStrategy interface
**Reason**: `priority()` was a hidden preference outside the cost.
**Migration**: Remove the override of `priority()` and give the Operation a weight. See "ExpansionStrategy has two questions and no priority".

### Requirement: Strategy registration via ServiceLoader and AutoService
**Reason**: The list was sorted by `priority()`, which no longer exists.
**Migration**: See "Strategies are discovered through one ServiceLoader call" and "The order of the strategies has no effect on the plan". The registration of a strategy does not change.
