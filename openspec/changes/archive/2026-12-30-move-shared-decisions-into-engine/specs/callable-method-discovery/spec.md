# Spec Delta

## MODIFIED Requirements

### Requirement: CallableMethods has a query by type and a query by name

`CallableMethods` SHALL expose exactly two queries. `producing(TypeMirror)` SHALL return each candidate whose resolved return type is assignable to the type, apart from a candidate that a reader declared as called only by its name (see `explicit-conversion-method`). `named(String)` SHALL return each candidate with that method name, also such a one. Both SHALL return an empty stream if nothing matches. The interface SHALL NOT expose a mutation.

#### Scenario: producing matches covariantly
- **WHEN** `producing(<Animal>)` is invoked and the index contains `Pet adopt(Dog d)`, where `Pet` is assignable to `Animal`
- **THEN** the returned stream contains the candidate for `adopt(Dog)`

#### Scenario: A candidate that is called only by its name
- **WHEN** the index contains `@OnlyByName Pet find(Object key)`
- **THEN** `producing(<Pet>)` does not return it, and `named("find")` returns it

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
