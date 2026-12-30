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

### Requirement: MethodCandidate is the nullability source for callable methods

`MethodCandidate.method` SHALL be the source for the nullness of the result of a callable method. When `MethodCallBridge` produces a callable-method `Rule`, it SHALL give the nullness of the result through the type-query seam. It SHALL use the resolved return type, with the method as the scope. This includes the nullness of each type argument (see the `nullability` capability). `MethodCandidate` SHALL NOT have a field for the nullness of the result.

When percolate collects the callable methods, it SHALL resolve each parameter to a `TypeUse`, which includes its nullness. It SHALL use the resolved type of the parameter and its declaration. `MethodCandidate.parameters` SHALL give this `TypeUse`. `MethodCallBridge` SHALL use it for the premise of the parameter, and SHALL NOT ask for the nullness of a parameter.

#### Scenario: MethodCandidate exposes ExecutableElement unchanged
- **WHEN** the source of `MethodCandidate` is inspected
- **THEN** it exposes exactly the three fields `method`, `receiver` and `parameters`, with the accessors that Lombok generates
- **AND** it has no field for the nullness of the result, and no `producedFrom` field

#### Scenario: Bridge derives return-type nullability from MethodCandidate.method
- **WHEN** `MethodCallBridge` produces a callable-method `Rule` for a `MethodCandidate`
- **THEN** the nullness of the result of the rule is the nullness of the return position of that method, as the `nullability` capability defines it

#### Scenario: A parameter that can be null
- **WHEN** a callable method has the parameter `@Nullable String name`
- **THEN** the `TypeUse` of this parameter in `MethodCandidate.parameters` is `NULLABLE`
- **AND** the premise that `MethodCallBridge` produces for it has this `TypeUse`
