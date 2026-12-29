# Spec Delta

## ADDED Requirements

### Requirement: The manual explains the code of an extension

The page for authors SHALL have one part about generated code. It SHALL show what a code can ask for, each of the three forms, and how to use a body as a lambda and as a block. It SHALL say when a container must state that its type is found from the place, with the example of a class that is created with a diamond. The parts about conversions, containers and text forms SHALL refer to it.

#### Scenario: A simple conversion
- **WHEN** an author reads the part about conversions
- **THEN** its example is complete with one value and one line of code, and the part about generated code is not necessary for it

#### Scenario: A container with its own class
- **WHEN** an author writes a container that is created with `new BoxImpl<>(…)`
- **THEN** the page shows the statement that it needs, and the error without it

### Requirement: The migration page shows each old form of code

The migration page SHALL show each removed interface for generated code and each removed factory of a rule, before and after. It SHALL do the same for the operations of a container and of a text form.

#### Scenario: A mapping with a lambda
- **WHEN** an author has code in a `ScopeCodegen`
- **THEN** the page shows the same mapping with the new contract
