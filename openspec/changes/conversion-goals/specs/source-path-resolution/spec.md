# Spec Delta

## ADDED Requirements

### Requirement: A path is read segment by segment

The engine SHALL read a source path from its first segment, and SHALL ask all strategies for each segment with the type of the value before it. It SHALL continue from each accessor with a different type or nullness. The first segment SHALL name a parameter of the method.

#### Scenario: Two segments
- **WHEN** a binding reads `p.address.street`
- **THEN** the generated code calls `getAddress()` and then `getStreet()` on its result

#### Scenario: A getter and a field with one type
- **WHEN** a segment `name` has the accessor `getName()` and a public field with the same type and nullness
- **THEN** the generated code calls `getName()`, independent of the order of the strategies

## REMOVED Requirements

### Requirement: Path resolvers emit accessor Operations per segment
**Reason**: A path gives sources for a goal and no operations.
**Migration**: See "A path is read segment by segment".

### Requirement: Input-root base case resolves against the Value's own scope
**Reason**: There are no scopes.
**Migration**: See "A path is read segment by segment".
