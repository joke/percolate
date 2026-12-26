# Spec Delta

## REMOVED Requirements

### Requirement: Builder assembly gates on a subset of declared children
**Reason**: The class decides how it is built.
**Migration**: See `target-construction`. A property without a supply needs `@Unset`.

### Requirement: Assembly forms are arbitrated by a ranked, priced preference
**Reason**: The class decides how it is built.
**Migration**: See `target-construction`.

### Requirement: Each builder convention has a rank
**Reason**: The order of the conventions is fixed and has no weight.
**Migration**: See `target-construction`.


### Requirement: Builder assembly is documented with a worked example
**Reason**: The page describes the preference and the subset rule.
**Migration**: See `user-manual`, "The manual shows how a target is built".

## MODIFIED Requirements

### Requirement: The engine gains no knowledge of builders

The expansion engine, cost fold, plan extraction, and code-generation stage SHALL remain entirely free of builder vocabulary: a builder operation SHALL be indistinguishable from a constructor operation at the operation boundary. No engine class SHALL reference a builder or a builder convention.

#### Scenario: The engine treats a builder operation like any other assembly
- **WHEN** the engine asks for the premises of a builder strategy's `Rule`
- **THEN** it answers each member premise exactly as it answers those of `ConstructorCall`, with no builder-specific branch

#### Scenario: No engine source names a builder
- **WHEN** the `processor` module's sources are inspected
- **THEN** no class in the expansion, extraction, or generation stages references a builder type or a builder convention
