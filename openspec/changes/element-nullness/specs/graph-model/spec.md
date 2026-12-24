# Spec Delta

## MODIFIED Requirements

### Requirement: Value identity and dedup

`MapperGraph.valueFor(scope, location, type, nullness)` SHALL get-or-create a `Value` keyed by all
four components. The nullness SHALL include the nullness of each type argument, at each depth. Nullness is part of identity (under JSpecify, `String!` and `String?` are different
types): every `Value` has one definite nullness, never resolved per chosen producer. Type-identical
demands dedup to a shared `Value`; type- or nullness-divergent demands are distinct `Value`s.
Expansion-minted conversion intermediates route through the same rule (no per-producer leaf
duplication). A declared target and a step of a conversion have different locations, so they are distinct
`Value`s also with the same type and nullness. The return value of a method, a member or argument of an assembly, and
the result in a child scope are declared; an input of a conversion that has no source yet is a step.

#### Scenario: Type-identical ports share a Value
- **WHEN** two overloaded constructors both declare a port `street:String` with equal nullness
- **THEN** both Operations' port edges originate from the same `Value` instance

#### Scenario: Type-divergent ports get distinct Values
- **WHEN** overloaded constructors declare ports `number:int` and `number:long`
- **THEN** two distinct `Value`s exist and both are independently producible

#### Scenario: A step is not the declared target
- **WHEN** one constructor declares a `Mono<T>`, a second one declares a `Flux<T>` for the same name, and the `Flux<T>` is made from a `Mono<T>`
- **THEN** the declared `Mono<T>` and the step `Mono<T>` are two `Value`s, and the order of the expansion has no effect on which one is declared

#### Scenario: Element nullness gives distinct Values
- **WHEN** two ports with the same name and place declare `List<String>` and `List<@Nullable String>`
- **THEN** two distinct `Value`s exist

### Requirement: Value vertex type

`Value` represents a typed variable: it SHALL carry a `Location`, a `Scope`, one
value for its type and its nullness, including the nullness of each type argument, and the ordered list of **refusals** recorded against it
(productions considered and found inadmissible, each carrying an opaque position handle and a message). Type and
nullness are set when the `Value` is created and do not change. `Value` SHALL
NOT carry group labels, directives, codegen, or weight. A `Value` is an OR over its inbound producer
`Operation`s; its refusals are not producers and take no part in the cost fold.

The refusal shape SHALL be feature-neutral: it SHALL name no strategy, annotation, or user-facing concept, and
SHALL be the single channel by which an inadmissible production is remembered.

#### Scenario: Typing is write-once
- **WHEN** the public surface of `Value` is inspected
- **THEN** the type and the nullness are not optional, and no operation changes them

#### Scenario: Value carries no engine bookkeeping
- **WHEN** the public surface of `Value` is inspected
- **THEN** it exposes no group membership, no directive, no codegen, and no weight

#### Scenario: Refusals are not producers
- **WHEN** a `Value` carries both producers and refusals
- **THEN** the cost fold and plan extraction consider only the producers

#### Scenario: The refusal shape names no feature
- **WHEN** the refusal type is inspected
- **THEN** it carries only a position handle and a message, and no field, method, or parameter naming a strategy, annotation, or feature

### Requirement: Operation vertex type

`Operation` SHALL represent a single production (constructor call, accessor, conversion, container
operation, constant), carrying a **human-readable `label`** (the strategy-supplied, fully-typed
production description, e.g. `int→long` or `new Address(int, String)`), its codegen, its weight, an
ordered **port signature** (per port: name, declared type, declared nullness — the former consumer
`Slot` contract), a **totality** flag (`total`/`partial`, where partial means the production may throw
on a structurally-valid input, and percolate selected this risk, e.g. a blocking read). It SHALL NOT carry a producing-strategy FQN and SHALL NOT carry a
child `Scope`: an element edge connects it to the result that it needs from one. An
`Operation` is an AND over its inputs: it is usable only when every port is fed and the result of its
element edge, if it has one, is available.

#### Scenario: Operation owns the consumer contract
- **WHEN** code generation needs a port's declared type and nullness
- **THEN** it reads the Operation's port signature, never an edge label or a grouping label

#### Scenario: Operation label is the typed production, not a codegen class
- **WHEN** an Operation's `label` is read
- **THEN** it is the strategy-supplied production description (e.g. `int→long`), never a codegen
  lambda's class name
- **AND** the Operation exposes no `strategyFqn`

#### Scenario: Partial production is flagged
- **WHEN** an Operation that waits for one value of a reactive type is added
- **THEN** it is flagged `partial`; a total production (e.g. `flatMap`, `[coalesce]`, a constructor)
  is flagged `total` (consumed by `plan-extraction` totality dominance)

#### Scenario: Zero-port Operations are valid
- **WHEN** a constant production is added
- **THEN** it is an `Operation` with an empty port signature and no inbound dependency edges
