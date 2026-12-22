# Spec Delta

## MODIFIED Requirements

### Requirement: A REQUIRE port that cannot be sourced is refused with an engine-worded reason

The engine SHALL refuse the candidate and record a refusal naming the port, the binding name, and (for a type
mismatch) both types, when a port declares on-miss `REQUIRE` and no feeding `Value` can be sourced — because the
binding name is not published in scope, or the published binding's type is not assignable to the port's declared
type. The refusal SHALL be positioned at the operation's call target when it carries one whose receiver is the mapper
itself, else at the mapper type.

The message SHALL be written in port vocabulary and SHALL name no annotation, strategy, or feature. The engine
SHALL NOT re-derive which candidates a strategy considered: it reports only about specs a strategy actually
offered.

#### Scenario: An unpublished binding name is refused
- **WHEN** a candidate declares a `BY_NAME`/`REQUIRE` port for a binding name no enclosing scope publishes
- **THEN** the candidate is refused with a message naming the port and the missing binding name

#### Scenario: A type-incompatible binding is refused
- **WHEN** a `BY_NAME`/`REQUIRE` port's binding is published with a type not assignable to the port's declared type
- **THEN** the candidate is refused with a message naming both types

#### Scenario: The engine reports only about offered specs
- **WHEN** a callable method carrying an unsatisfiable named parameter is never offered by any strategy for a demand
- **THEN** no refusal is recorded for it, because the engine walks no candidate set of its own

#### Scenario: The message names no feature
- **WHEN** a `REQUIRE`-port refusal message is inspected
- **THEN** it names the port, the binding name and the types, and mentions no annotation or strategy

#### Scenario: A refusal for a method of a used type is positioned at the mapper
- **WHEN** a candidate calls a method of a used type and its `REQUIRE` port cannot be sourced
- **THEN** the refusal is positioned at the mapper type, and its message names the port and the binding name
