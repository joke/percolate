# Spec Delta

## ADDED Requirements

### Requirement: CallableMethods has a query by type and a query by name

`CallableMethods` SHALL expose exactly two queries. `producing(TypeMirror)` SHALL return each candidate whose resolved return type is assignable to the type. `named(String)` SHALL return each candidate with that method name. Both SHALL return an empty stream if nothing matches. The interface SHALL NOT expose a mutation.

#### Scenario: producing matches covariantly
- **WHEN** `producing(<Animal>)` is invoked and the index contains `Pet adopt(Dog d)`, where `Pet` is assignable to `Animal`
- **THEN** the returned stream contains the candidate for `adopt(Dog)`

#### Scenario: producing returns empty when no candidate matches
- **WHEN** `producing(<UnrelatedType>)` is invoked and no return type is assignable to it
- **THEN** the returned stream is empty

#### Scenario: producing resolves an inherited generic return type
- **WHEN** the mapper inherits `T conv(S source)` from `Base<Customer, CustomerView>` and `producing(<CustomerView>)` is invoked
- **THEN** the returned stream contains the candidate for `conv`, with the parameter type `Customer`

#### Scenario: named returns overloads and used methods
- **WHEN** the mapper has two methods `text` and a used type has one method `text`
- **THEN** `named("text")` returns three candidates

#### Scenario: named returns empty for an unknown name
- **WHEN** `named("missing")` is invoked
- **THEN** the returned stream is empty

## REMOVED Requirements

### Requirement: CallableMethods exposes producing(TypeMirror) only
**Reason**: The conversion method of a binding is found by its name.
**Migration**: See "CallableMethods has a query by type and a query by name". An implementor of the interface must add `named(String)`.
