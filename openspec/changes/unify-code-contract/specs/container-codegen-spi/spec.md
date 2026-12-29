# Spec Delta

## ADDED Requirements

### Requirement: An operation of a container is code that exists or not

Each operation of a container SHALL give its code without the value to which it is applied. An operation that a container does not have SHALL give no code. Percolate SHALL decide from this alone if a mapping is possible, and SHALL NOT render code for this decision.

#### Scenario: A sequence that cannot be made
- **WHEN** a sequence of a third party has no code to end a `java.util.stream.Stream`
- **THEN** a `List<A>` does not feed it, and percolate renders no code of the sequence

#### Scenario: A presence type that blocks
- **WHEN** a presence type has no code to read its value, and a mapper maps it to a `@Nullable` value
- **THEN** percolate offers no mapping, and does not fail

### Requirement: A container states that its type is found from the place

A container SHALL be able to state for each operation that the compiler finds the type of the created value only from its place (see `generated-code-contract`). The built-in containers SHALL use the same statement.

#### Scenario: A container with a different class
- **WHEN** a container `Box` is created as `new BoxImpl<>(value)`, and states this
- **THEN** it can be the content of each other container

## MODIFIED Requirements

### Requirement: Container codegen handles attach to rules

The code of a container SHALL be the code of the rule that uses it, or a part of it. The code of a rule with a body SHALL
write the call of the container around the lambda that it gets. The engine SHALL own only the walk through the plan, and
SHALL get each text about a container from the code of a rule. A new container SHALL need no change of the engine.

#### Scenario: Handle weaves around the lambda
- **WHEN** the engine renders a rule of a container that has a body
- **THEN** the code of the rule gets the rendered plan of the premise as a lambda, and writes the call around it

#### Scenario: One class per container still suffices
- **WHEN** a developer adds support for a new container type
- **THEN** one class states the type and gives the code, and the engine does not change

#### Scenario: Nested containers nest lambdas
- **WHEN** the target is `List<List<B>>` from `List<List<A>>`
- **THEN** the body of the chosen lambda contains another lambda
