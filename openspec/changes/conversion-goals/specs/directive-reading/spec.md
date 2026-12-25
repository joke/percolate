# Spec Delta

## ADDED Requirements

### Requirement: The sink of a reader has four entries

A reader SHALL be able to declare a binding, an option of a binding, a named input of the method, and a rejection of a declaration. A rejection SHALL be reported in each case, also if nothing uses the declared target. The declared children of a target SHALL be derived from the bound paths.

#### Scenario: A rejection
- **WHEN** a reader rejects a declaration
- **THEN** the compilation fails with the text of the reader at the position of the declaration

#### Scenario: Children of a target
- **WHEN** a reader binds `address.zip` and `address.city`
- **THEN** the target `address` has the children `zip` and `city`

## REMOVED Requirements

### Requirement: DirectiveSink accepts bindings, inputs, scope inputs, constraints and rejections
**Reason**: No reader used the entry for constraints.
**Migration**: See "The sink of a reader has four entries".
