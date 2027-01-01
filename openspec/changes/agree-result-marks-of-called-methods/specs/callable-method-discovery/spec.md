# Spec Delta

## MODIFIED Requirements

### Requirement: MethodCandidate carries method and receiver

`MethodCandidate` SHALL be an immutable Lombok `@Value` type with five fields:

- `ResolvedMethod method` — the method, with its parameter types, return type and exception types resolved against the type that contains it. It also exposes the `ExecutableElement` for names, annotations and modifiers.
- `Receiver receiver` — an abstraction over the call expression's receiver (e.g. `this`).
- `List<CallParameter> parameters` — the parameters in the order of the declaration (see `expansion-strategy-spi`).
- `TypeUse result` — the type of the result, with its nullness and its marks for modifiability.
- `Optional<String> unnamed` — why the names of the parameters cannot be used, as a text for an error, or empty if they can.

`MethodCandidate` SHALL NOT carry pre-computed weights; consumers compute weight from the candidate's method and the bridge query.

#### Scenario: MethodCandidate exposes its fields
- **WHEN** a `MethodCandidate` is constructed with a method, a receiver, parameters, a result and a reason
- **THEN** `getMethod()`, `getReceiver()`, `getParameters()`, `getResult()` and `getUnnamed()` return those values

#### Scenario: MethodCandidate is value-equal
- **WHEN** two `MethodCandidate` instances are constructed with equal fields
- **THEN** they are `equal` and have equal `hashCode`s

#### Scenario: One inherited method in two containers gives two candidates
- **WHEN** two types inherit the same method from a generic base type with different type arguments
- **THEN** the candidate of each type carries the types that result from its own type arguments

#### Scenario: A class file without parameter names
- **WHEN** a method comes from a class file that does not contain the names of its parameters
- **THEN** `getUnnamed()` contains the text that names the class file and `-parameters`

### Requirement: MethodCandidate is the nullability source for callable methods

When percolate collects the callable methods, it SHALL resolve the result to a `TypeUse`. It SHALL use the resolved return type, with the method as the scope. This includes the nullness of each type argument (see the `nullability` capability). `MethodCandidate.result` SHALL give this `TypeUse`. `MethodCallBridge` SHALL use it for the result of its `Rule`, and SHALL NOT ask for the nullness of the result.

It SHALL also resolve each parameter to a `TypeUse`, which includes its nullness. It SHALL use the resolved type of the parameter and its declaration. `MethodCandidate.parameters` SHALL give this `TypeUse`. `MethodCallBridge` SHALL use it for the premise of the parameter, and SHALL NOT ask for the nullness of a parameter.

#### Scenario: MethodCandidate exposes ExecutableElement unchanged
- **WHEN** the source of `MethodCandidate` is inspected
- **THEN** it exposes exactly the five fields `method`, `receiver`, `parameters`, `result` and `unnamed`, with the accessors that Lombok generates
- **AND** it has no `producedFrom` field

#### Scenario: Bridge derives return-type nullability from MethodCandidate.method
- **WHEN** `MethodCallBridge` produces a callable-method `Rule` for a `MethodCandidate`
- **THEN** the nullness of the result of the rule is the nullness of the return position of that method, as the `nullability` capability defines it

#### Scenario: The bridge uses the result of the candidate
- **WHEN** `MethodCallBridge` produces a callable-method `Rule` for a `MethodCandidate`
- **THEN** the result of the rule is `MethodCandidate.result`, and the bridge does not read the declaration of the method

#### Scenario: A parameter that can be null
- **WHEN** a callable method has the parameter `@Nullable String name`
- **THEN** the `TypeUse` of this parameter in `MethodCandidate.parameters` is `NULLABLE`
- **AND** the premise that `MethodCallBridge` produces for it has this `TypeUse`
