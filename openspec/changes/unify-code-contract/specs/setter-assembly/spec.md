# Spec Delta

## MODIFIED Requirements

### Requirement: Setter assembly renders a call to a generated helper method

The code of the operation SHALL render exactly one method call. The setter statements SHALL live in a class member the operation requests through `MemberRequest.method`, so the operation still renders a single expression and the SPI gains no composable statement shape.

The requested method SHALL declare the target type as its return type, one parameter per declared child in declared order typed by that child's setter parameter, and a body that constructs the target through its no-argument constructor, calls each setter in declared order, and returns the constructed value. The body SHALL allocate its local name through a `NameAllocator`, because a bean may declare a property named after that local.

Each premise's type SHALL be the matching setter's parameter type, and each premise's nullness SHALL be read at that parameter, exactly as the other assembly forms do.

#### Scenario: The operation renders a single call
- **WHEN** the codegen of a setter-assembly operation for `Person` renders
- **THEN** it emits one call to the requested member, passing one argument per declared child in declared order

#### Scenario: The requested member carries the setter sequence
- **WHEN** the member `SetterAssembly` requests for `Person` with declared children `{name, age}` is inspected
- **THEN** its return type is `Person`
- **AND** its parameters are typed by `setName` and `setAge` in that order
- **AND** its body constructs a `Person`, calls `setName` then `setAge`, and returns the constructed value

#### Scenario: The local name never collides with a property
- **WHEN** `Person` declares a property named after the helper's local
- **THEN** the generated helper body names its local differently and still compiles

#### Scenario: Premise types come from the setters
- **WHEN** `setAge(int)` matches the declared child `age`
- **THEN** the `age` member premise carries type `int`
