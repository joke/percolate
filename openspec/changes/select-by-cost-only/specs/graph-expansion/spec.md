# Spec Delta

## ADDED Requirements

### Requirement: Each matching input is offered

If a port without a declared source matches more than one input of its scope by type, the engine SHALL land one Operation for each matching input. It SHALL NOT select one of them. The order of the parameters SHALL NOT have an effect on the plan.

#### Scenario: Two parameters fit a conversion
- **WHEN** a mapper declares `String pick(UUID a, UUID b)` and has one conversion from `UUID` to `String`
- **THEN** the compilation fails with an ambiguity that names `a` and `b`

#### Scenario: Two parameters fit a template port
- **WHEN** a container conversion can use two parameters with the same type and the costs are equal
- **THEN** the compilation fails with an ambiguity

#### Scenario: Declared sources are not affected
- **WHEN** `Diff compare(Person before, Person after)` declares a source for each target
- **THEN** the compilation succeeds, and each target uses its declared source

### Requirement: An abstract method does not delegate to its equal in a used type

The engine SHALL refuse a call of a used method as the producer of the return value of an abstract mapper method if both have the same parameter types and return type and the argument is the whole parameter. The refusal SHALL use the one admissibility mechanism (see `demand-constraints`).

#### Scenario: The own body is generated
- **WHEN** a mapper declares an abstract method from `Customer` to `CustomerView` and a used type has a method with the same types
- **THEN** the generated body assembles `CustomerView`

#### Scenario: The own body cannot be generated
- **WHEN** no plan exists for the body of the abstract method
- **THEN** the compilation fails, and percolate does not call the used method instead

## MODIFIED Requirements

### Requirement: The driver fans out per port and dedups Operation specs

The driver SHALL convert each accepted strategy match into one atomic `AddOperation` delta, fanning
out one demand per port, and SHALL deduplicate structurally identical Operation specs by signature
(`label`, call target, produced output type, and port `name:type:nullness` tuples) per demand before landing them. Two Operations of one `Value` with the same signature and the same bound sources SHALL be one Operation in the graph.

#### Scenario: Identical specs collapse
- **WHEN** two strategies emit structurally identical Operation specs for one demand
- **THEN** only one Operation is added to the graph

#### Scenario: Two receivers are two Operations
- **WHEN** the mapper and a used type each have a method with the same name and the same types
- **THEN** the graph contains one Operation for each of them

#### Scenario: One accessor is landed again
- **WHEN** two bindings read the same source path
- **THEN** the graph contains one accessor Operation for that path, and no ambiguity is reported

## REMOVED Requirements

### Requirement: Type-matched source selection SHALL be deterministic
**Reason**: The engine selected the first parameter without a message.
**Migration**: See "Each matching input is offered". Write a `default` method that uses the correct parameter.
