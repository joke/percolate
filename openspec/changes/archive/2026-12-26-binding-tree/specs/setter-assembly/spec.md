# Spec Delta

## REMOVED Requirements

### Requirement: Setter assembly gates on a no-argument constructor and containment
**Reason**: The class decides how it is built.
**Migration**: See `target-construction`. A property without a supply needs `@Unset`.

## MODIFIED Requirements

### Requirement: The engine gains no knowledge of setters

The expansion engine, the cost fold, plan extraction, and the code-generation stage SHALL remain free of setter vocabulary. A setter-assembly operation SHALL be indistinguishable from a constructor operation at the operation boundary. No engine class SHALL reference a setter or a bean convention.

#### Scenario: The engine treats a setter operation like any other assembly
- **WHEN** the engine uses the `Rule` of a setter assembly
- **THEN** it applies the same premise handling, cost search, and plan extraction it applies to a constructor rule

#### Scenario: No engine class names the setter form
- **WHEN** the processor's engine sources are inspected
- **THEN** none references `SetterAssembly` or a `set` prefix convention
