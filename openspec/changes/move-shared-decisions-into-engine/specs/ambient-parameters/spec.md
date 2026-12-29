# Spec Delta

## ADDED Requirements

### Requirement: A reader alone reads the annotation of a called method

A strategy that calls a method with a named-binding parameter SHALL declare the premise of this parameter as `Premise.named`, with the name that percolate gives for the parameter. The strategy SHALL NOT read the annotation, and SHALL NOT consult the named inputs of the scope. The engine resolves the name.

#### Scenario: MethodCallBridge declares a by-name premise
- **WHEN** `MethodCallBridge` offers a call to a candidate whose parameter is annotated
- **THEN** it emits a `named` premise with the name that the candidate states for this parameter

#### Scenario: An annotation of a third party
- **WHEN** a reader of a third party declares a parameter of the candidate as inherited, and the parameter has no `@Ambient`
- **THEN** `MethodCallBridge` treats it as one with `@Ambient`

## MODIFIED Requirements

### Requirement: @Ambient's meaning is owned by a directive reader

`@Ambient` SHALL be interpreted by a `DirectiveReader` shipped beside the built-in strategies, which publishes
each annotated parameter as a **named scope input with inherited visibility**, for a mapper method and for each method that percolate can call. No class in the
`processor` module and no strategy for calls SHALL read `@Ambient`.

The engine SHALL know only the mechanism — a scope input that carries a name and is visible to descendant
scopes — and SHALL use no term naming this feature in any type, field, method, parameter, or enum constant.

#### Scenario: The reader publishes the parameter as a named inherited input
- **WHEN** the reader processes `OrderView map(Customer customer, @Ambient Order order)`
- **THEN** it publishes the `order` parameter as a scope input named `"order"` with inherited visibility

#### Scenario: The processor module reads no @Ambient
- **WHEN** the `processor` module's sources are inspected
- **THEN** no class imports `@Ambient` or resolves its key

#### Scenario: The engine's vocabulary names no feature
- **WHEN** the engine's goal and binding types are inspected
- **THEN** no type, field, method, parameter, or enum constant is named after this feature

## REMOVED Requirements

### Requirement: A candidate's named parameter is requested as a named premise

**Reason**: The strategy no longer reads the annotation itself.

**Migration**: See "A reader alone reads the annotation of a called method".
