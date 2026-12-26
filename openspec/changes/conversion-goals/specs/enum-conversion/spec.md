# Spec Delta

## ADDED Requirements

### Requirement: A strategy converts an enum

An `ExpansionStrategy` SHALL convert an enum to a different enum. No stage of the processor SHALL know enums. For a source that is not an enum, the strategy SHALL give a refusal and SHALL NOT throw an exception.

#### Scenario: Two enums
- **WHEN** the source and the target of a goal are different enums
- **THEN** the strategy offers a rule

#### Scenario: A text for an enum
- **WHEN** a mapper declares `Status map(String tag)`, and no conversion exists
- **THEN** the compilation fails with an error at the mapper, and the processor does not throw

### Requirement: A source constant without a target fails the compile

Every constant of the source enum SHALL be covered by either a same-name target constant or a `@MapEnum` override. A
source constant covered by neither SHALL cause the build to fail, and SHALL do so as a **positioned compile error**
in every case — the strategy SHALL NOT throw during code generation.

The check SHALL be made by the strategy for the source type of its goal, so an uncoverable source
is refused before it competes on cost. On a Java 14+ target the generated modern switch expression SHALL still omit
a `default` clause, so the compiler's own exhaustiveness check remains a second line of defence.

#### Scenario: Uncovered constant is refused
- **WHEN** `MyStatus` declares `NEW`, `COMPLETED`, `CANCELLED`, and only `NEW` and `COMPLETED` are covered
- **THEN** the strategy gives no rule, and the recorded refusal names the uncovered `CANCELLED`

#### Scenario: The refusal is reported as a compile error on either tier
- **WHEN** the target is Java 11 or Java 17 with the same enums and coverage
- **THEN** the processor reports a compile error naming the uncovered `CANCELLED` constant, and the processor does not throw

#### Scenario: The modern tier keeps its exhaustiveness check
- **WHEN** a conversion is generated for a Java 17 target
- **THEN** the generated switch expression carries no `default` clause

## REMOVED Requirements

### Requirement: Enum conversion is realised as a graph-expansion strategy
**Reason**: The strategy reads its source from the goal and needs no type variable.
**Migration**: See "A strategy converts an enum".

### Requirement: A non-enum grounded source is refused, not thrown
**Reason**: There is no bound of a type variable.
**Migration**: See "A strategy converts an enum".

### Requirement: An uncovered source constant fails the compile
**Reason**: Replaced by "A source constant without a target fails the compile", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.
