# Spec Delta

## MODIFIED Requirements

### Requirement: CallableMethods has a query by type and a query by name

`CallableMethods` SHALL expose exactly two queries. `producing(TypeUse)` SHALL return each candidate whose resolved return type is assignable to the type, without regard to the nullness, apart from a candidate that a reader declared as called only by its name (see `explicit-conversion-method`). `named(String)` SHALL return each candidate with that method name, also such a one. Both SHALL return an empty stream if nothing matches. The interface SHALL NOT expose a mutation.

#### Scenario: producing matches covariantly
- **WHEN** `producing(<Animal>)` is invoked and the index contains `Pet adopt(Dog d)`, where `Pet` is assignable to `Animal`
- **THEN** the returned stream contains the candidate for `adopt(Dog)`

#### Scenario: producing ignores the nullness
- **WHEN** `producing(<Pet>)` is invoked for a target that is `NON_NULL`, and the index contains `@Nullable Pet find(Object key)`
- **THEN** the returned stream contains the candidate for `find`, and the engine decides if the call fits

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
