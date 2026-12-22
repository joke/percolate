# Spec Delta

## MODIFIED Requirements

### Requirement: CallableMethods exposes producing(TypeMirror) only

The `CallableMethods` interface SHALL expose a single query method:

```java
public interface CallableMethods {
    Stream<MethodCandidate> producing(TypeMirror outputType);
}
```

`producing(outputType)` SHALL return every `MethodCandidate` whose method's resolved return type is assignable to `outputType` (covariant return). Strategies SHALL receive an empty stream if no candidate matches.

`CallableMethods` SHALL NOT expose any other query methods, mutation methods, or accessors. A `forward-walk` query (e.g. `accepting(inputType)`) is deliberately deferred — no v1 strategy needs it.

#### Scenario: producing returns a candidate whose return type is the queried type
- **WHEN** `callableMethods.producing(<Pet>)` is invoked and the index contains `Pet adopt(Dog d)`
- **THEN** the returned stream contains the corresponding `MethodCandidate`

#### Scenario: producing matches covariantly
- **WHEN** `callableMethods.producing(<Animal>)` is invoked and the index contains `Pet adopt(Dog d)` (where `Pet` is assignable to `Animal`)
- **THEN** the returned stream contains the `MethodCandidate` for `adopt(Dog)`

#### Scenario: producing returns empty when no candidate matches
- **WHEN** `callableMethods.producing(<UnrelatedType>)` is invoked and no candidate's return type is assignable to `UnrelatedType`
- **THEN** the returned stream is empty

#### Scenario: CallableMethods has no other public methods
- **WHEN** the source of the `CallableMethods` interface is inspected
- **THEN** the interface declares exactly one method (`producing`) and no default methods

#### Scenario: producing resolves an inherited generic return type
- **WHEN** the mapper inherits `T conv(S source)` from `Base<Customer, CustomerView>` and `callableMethods.producing(<CustomerView>)` is invoked
- **THEN** the returned stream contains the `MethodCandidate` for `conv`, with the parameter type `Customer`

### Requirement: MethodCandidate carries method and receiver

`MethodCandidate` SHALL be an immutable Lombok `@Value` type with two fields:

- `ResolvedMethod method` — the method, with its parameter types, return type and exception types resolved against the type that contains it. It also exposes the `ExecutableElement` for names, annotations and modifiers.
- `Receiver receiver` — an abstraction over the call expression's receiver (e.g. `this`).

`MethodCandidate` SHALL NOT carry pre-computed weights; consumers compute weight from the candidate's method and the bridge query.

#### Scenario: MethodCandidate exposes both fields
- **WHEN** a `MethodCandidate` is constructed with a method and receiver
- **THEN** `getMethod()` and `getReceiver()` return those values

#### Scenario: MethodCandidate is value-equal
- **WHEN** two `MethodCandidate` instances are constructed with equal method and receiver
- **THEN** they are `equal` and have equal `hashCode`s

#### Scenario: One inherited method in two containers gives two candidates
- **WHEN** two types inherit the same method from a generic base type with different type arguments
- **THEN** the candidate of each type carries the types that result from its own type arguments

### Requirement: MethodCandidate is the nullability source for callable methods

`MethodCandidate.method` SHALL be the authoritative source for callable-method nullability derivation. When `MethodCallBridge` produces a callable-method `OperationSpec`, it SHALL derive the produced value's `Nullability` via the demand's nullness oracle, from the resolved return type, the declared return type and the method as the scope (see the `nullability` capability). No nullness field is added to `MethodCandidate`.

Parameter nullability of the callable's input is similarly derived on demand from the resolved type and the declaration of the parameter when the bridge types the operation's input port.

The `DiscoverCallableMethodsStage` stage SHALL NOT precompute, cache, or attach any `Nullability` data to the candidate index. Nullability resolution is deferred to spec-production time.

#### Scenario: MethodCandidate exposes ExecutableElement unchanged
- **WHEN** the source of `MethodCandidate` is inspected
- **THEN** it exposes exactly the two fields `method` and `receiver` plus their Lombok-generated accessors
- **AND** no `nullability` or `producedFrom` field is added

#### Scenario: Bridge derives return-type nullability from MethodCandidate.method
- **WHEN** `MethodCallBridge` produces a callable-method `OperationSpec` for `MethodCandidate(method, receiver)`
- **THEN** the spec's output nullness is the nullness of the return position of that method, as the `nullability` capability defines it

#### Scenario: DiscoverCallableMethodsStage produces no Nullability state
- **WHEN** `DiscoverCallableMethodsStage.run(ctx)` completes
- **THEN** the produced `CallableMethods` instance carries no precomputed `Nullability` values
- **AND** no class in `processor/src/main/java/io/github/joke/percolate/processor/stages/discover/` imports `Nullability` or `NullabilityResolver`
