# Spec Delta

## ADDED Requirements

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
