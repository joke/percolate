# Spec Delta

## MODIFIED Requirements

### Requirement: Strategies stay myopic

An implementation of `Extension` SHALL NOT depend on the engine's internal packages, SHALL NOT receive or
traverse the goal table, and SHALL NOT read a candidate snapshot. A strategy decides locally from the question of its role and its
`ResolveCtx` and returns its answers as plain data. Returning a **refusal** is returning data and SHALL NOT be
treated as a side effect; a strategy SHALL NOT emit a diagnostic, write to the `Messager`, or mutate any shared
state.

A `DirectiveReader` is explicitly **not** myopic in the same sense — it sees a whole mapper method — but it SHALL
likewise depend on no engine internal package and SHALL communicate only through its `DirectiveSink`.

#### Scenario: A strategy reaches no engine internal
- **WHEN** the architecture test analyses the strategy modules
- **THEN** no strategy class depends on an engine internal package

#### Scenario: Each role is examined
- **WHEN** a conversion, a form of construction, an accessor, a container, a text form or a reader depends on an engine internal package
- **THEN** the architecture test fails

#### Scenario: A strategy emits no diagnostic
- **WHEN** the architecture test analyses the strategy modules
- **THEN** no strategy class depends on the `Messager` or on the processor's diagnostic types

#### Scenario: A reader reaches no engine internal
- **WHEN** the architecture test analyses the directive readers
- **THEN** no reader depends on an engine internal package, and each communicates only through its sink
