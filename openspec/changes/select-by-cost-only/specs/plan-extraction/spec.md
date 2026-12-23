# Spec Delta

## ADDED Requirements

### Requirement: Equal costs are an ambiguity

If two different producers of a `Value` in the selected plan have the same lowest cost, extraction SHALL report an ambiguity for that `Value`. It SHALL NOT select by identity, by name, by registration order or by creation order. An equal cost outside the selected plan SHALL have no effect.

#### Scenario: Two conversion methods are equal
- **WHEN** a mapper has `String a(UUID id)` and `String b(UUID id)`, and a `UUID` source feeds a `String` slot
- **THEN** the compilation fails

#### Scenario: The order of the declarations has no effect
- **WHEN** the two methods are declared in the opposite order
- **THEN** the compilation fails with an error that names the same two methods

#### Scenario: An equal cost on a rejected route
- **WHEN** two producers of an intermediate value have equal costs and a cheaper route does not use that value
- **THEN** no ambiguity is reported

#### Scenario: The selection is repeatable
- **WHEN** the same sources are compiled more than once
- **THEN** each compilation gives the same plan or the same error

### Requirement: Cost is a vector of four ordered components

Selection SHALL compare one `Cost` value. Its components SHALL be, in this order: **totality** (fewer partial Operations win), **weight** (the lower sum wins), **used declarations** (more consumed directive inputs win), and **origin** (the lower sum wins). At an Operation the components add. At a `Value` the minimum wins. A new preference SHALL be a new component, with no change to the fold or to a strategy.

#### Scenario: Totality wins over weight
- **WHEN** two producers differ in totality
- **THEN** the producer with fewer partial Operations wins, independent of weight

#### Scenario: Weight wins over origin
- **WHEN** a method of the mapper itself needs one more conversion step than a method of a used type
- **THEN** the method of the used type wins

#### Scenario: A declared default wins at equal weight
- **WHEN** a binding declares a `defaultValue`, and the source has no declared nullness
- **THEN** the plan uses the default, also if a conversion is before the target

#### Scenario: A declared option does not cause a detour
- **WHEN** a binding declares a `zone`, its source and target have the same type, and a longer route could use the zone
- **THEN** the plan assigns the value directly, and the processor reports that the `zone` has no effect

### Requirement: Origin prefers the mapper itself, then the order of uses

The origin of a call SHALL be 0 for a method of the mapper itself and the one-based position in `uses` for a method of a used type. The origin of each other Operation SHALL be 0. No strategy SHALL supply or read the origin.

#### Scenario: A strategy does not know the origin
- **WHEN** the offers of the conversion-method strategy for an own method and for a used method are compared
- **THEN** they have the same weight and no other statement of preference

## REMOVED Requirements

### Requirement: Deterministic tie-breaking
**Reason**: A tie was resolved by the creation order, which the author cannot see.
**Migration**: See "Equal costs are an ambiguity". Remove one of the methods, or replace the mapping with a method that calls the correct one.

### Requirement: Cost is a lexicographically-ordered vector
**Reason**: The vector has two more components, and no tie-break exists outside it.
**Migration**: See "Cost is a vector of four ordered components".
