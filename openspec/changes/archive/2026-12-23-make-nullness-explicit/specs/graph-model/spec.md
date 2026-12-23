# Spec Delta

## MODIFIED Requirements

### Requirement: IncomingValues interface
The `IncomingValues` interface SHALL be defined in the SPI package `io.github.joke.percolate.spi` (it is part of the codegen author surface, consumed by `OperationCodegen.render`), exposing the upstream-rendered inputs to an operation's codegen. The interface SHALL declare:

```java
interface IncomingValues {
    CodeBlock single();
    CodeBlock byGroupPosition(int idx);
    CodeBlock byName(String slotName);
    CodeBlock member(String dedupKey);
    String lambdaName(TypeMirror type);
}
```

The processor SHALL supply a concrete `IncomingValuesImpl` in its generate stage that keys the rendered port values by name.

`member` SHALL give the reference to a class-level member that the operation requested. `lambdaName` SHALL give a name for the parameter of a lambda that the codegen writes itself. The name SHALL be different from each other name in the generated method.

#### Scenario: IncomingValues exposes three accessors
- **WHEN** the `IncomingValues` interface is inspected
- **THEN** it declares `single()`, `byGroupPosition(int)` and `byName(String)` for the inputs, all returning `CodeBlock`

#### Scenario: Two lambdas in one method
- **WHEN** a codegen asks for a lambda name two times for the same type
- **THEN** the two names are different, and neither is equal to a parameter of the method

### Requirement: Operation vertex type

`Operation` SHALL represent a single production (constructor call, accessor, conversion, container
operation, constant), carrying a **human-readable `label`** (the strategy-supplied, fully-typed
production description, e.g. `int→long` or `new Address(int, String)`), its codegen, its weight, an
ordered **port signature** (per port: name, declared type, declared nullness — the former consumer
`Slot` contract), a **totality** flag (`total`/`partial`, where partial means the production may throw
on a structurally-valid input, e.g. the parsing of a text), and optionally an
owned child `Scope` (container element mapping). It SHALL NOT carry a producing-strategy FQN. An
`Operation` is an AND over its ports: it is usable only when every port is fed.

#### Scenario: Operation owns the consumer contract
- **WHEN** code generation needs a port's declared type and nullness
- **THEN** it reads the Operation's port signature, never an edge label or a grouping label

#### Scenario: Operation label is the typed production, not a codegen class
- **WHEN** an Operation's `label` is read
- **THEN** it is the strategy-supplied production description (e.g. `int→long`), never a codegen
  lambda's class name
- **AND** the Operation exposes no `strategyFqn`

#### Scenario: Partial production is flagged
- **WHEN** an Operation that parses a text is added
- **THEN** it is flagged `partial`; a total production (e.g. `flatMap`, `[coalesce]`, a constructor)
  is flagged `total` (consumed by `plan-extraction` totality dominance)

#### Scenario: Zero-port Operations are valid
- **WHEN** a constant production is added
- **THEN** it is an `Operation` with an empty port signature and no inbound dependency edges
