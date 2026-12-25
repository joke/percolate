# Spec Delta

## ADDED Requirements

### Requirement: The spec of each form of construction covers its shape

The unit spec of each form of construction SHALL cover a class with this form, each reason why a class does not have it, the names and types of the properties, and which of them are required. It SHALL use a mocked `ResolveCtx`.

#### Scenario: A builder without a build method
- **WHEN** the spec of a builder convention asks for a class whose builder has no accessible `build()` method
- **THEN** it asserts that the class does not have this form

#### Scenario: Required properties
- **WHEN** the spec for constructors asks for a class with one constructor and one additional setter
- **THEN** it asserts that the parameters are required and that the property of the setter is optional

## REMOVED Requirements

### Requirement: Builder strategy unit specs cover discovery, the subset gate, and pricing
**Reason**: Forms of construction do not compete, and the declarations do not select them.
**Migration**: See "The spec of each form of construction covers its shape".

### Requirement: ConstructorCall's unit spec covers its self-pricing
**Reason**: Forms of construction do not compete, and the declarations do not select them.
**Migration**: See "The spec of each form of construction covers its shape".

### Requirement: SetterAssembly's unit spec covers its gate, its member request, and its rank pricing
**Reason**: Forms of construction do not compete, and the declarations do not select them.
**Migration**: See "The spec of each form of construction covers its shape".

### Requirement: The construction preference parser is covered by its own unit spec
**Reason**: Forms of construction do not compete, and the declarations do not select them.
**Migration**: See "The spec of each form of construction covers its shape".
