# Spec Delta

## ADDED Requirements

### Requirement: A rule with branches renders one body for each branch

A rule with branches SHALL render the plan of each branch as a body of its own. A value that a branch needs SHALL be made only in this branch. The source SHALL be evaluated once. A name SHALL NOT hide a parameter or a local variable around it.

#### Scenario: A value for one branch
- **WHEN** only the "otherwise" reads a property of the source
- **THEN** the generated code reads it only in the "otherwise"

#### Scenario: A source that is read from a path
- **WHEN** the branches apply to the value at `owner.pet`
- **THEN** the generated code calls `getPet` one time

#### Scenario: A parameter with the name of a branch
- **WHEN** a method has an `@Ambient` parameter `dogDto`, and a branch has the source type `DogDto`
- **THEN** the variable of the branch has a different name, and the code compiles

### Requirement: Branches below the return value have a helper method

If a rule with branches stands where only an expression is possible, the engine SHALL render it as the body of a helper method. The helper method SHALL get the source and each parameter of the mapper method that a branch uses.

#### Scenario: A nullable source
- **WHEN** a method with a `@Nullable` source and a `@Nullable` target declares branches
- **THEN** a present value goes to a helper method, and `null` gives `null`

#### Scenario: An ambient value in a helper method
- **WHEN** a branch of this method needs an `@Ambient` value
- **THEN** the helper method has a parameter for it
