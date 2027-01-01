# Spec Delta

## ADDED Requirements

### Requirement: All declarations of a called method say the same to percolate

If a type inherits one method that percolate can call from two super-types, the declarations SHALL have the same inherited value at each parameter and the same `@OnlyByName`. A difference SHALL be one permanent compile error for the method, also if no mapping calls it. The error SHALL name the method and the type that inherits it, and SHALL tell the author to declare the method in this type.

#### Scenario: An ambient parameter in one declaration
- **WHEN** a used type inherits `Box box(String s, @Ambient Integer k)` and `Box box(String s, Integer k)` from two interfaces
- **THEN** the compilation fails for both orders of the names of the interfaces, and the error names `box` and the used type

#### Scenario: Two different keys
- **WHEN** one declaration has `@Ambient("a") Integer k`, and the other one has `@Ambient("b") Integer k`
- **THEN** the compilation fails with the same error

#### Scenario: Two keys from different parameter names
- **WHEN** one declaration has `@Ambient Integer a`, and the other one has `@Ambient Integer b`
- **THEN** the compilation fails with the same error

#### Scenario: Only by its name in one declaration
- **WHEN** only one of the two declarations has `@OnlyByName`
- **THEN** the compilation fails with the same error

#### Scenario: Equal annotations
- **WHEN** a used type inherits two declarations with `@Ambient("a")` at the same parameter, and the parameters have different names
- **THEN** the mapper compiles, and the parameter gets the ambient value `a`

#### Scenario: The used type declares the method
- **WHEN** the two interfaces have a different `@Ambient`, and the used type declares the method itself
- **THEN** the mapper compiles, and the declaration of the used type decides

#### Scenario: An abstract method of the mapper
- **WHEN** two super-types of a mapper declare one abstract method, and only one of them has `@Ambient` at a parameter
- **THEN** the compilation fails with the one error that percolate reports for the abstract methods of a mapper, and not with a second one for the same difference

## MODIFIED Requirements

### Requirement: MethodCandidate carries method and receiver

`MethodCandidate` SHALL be an immutable Lombok `@Value` type with four fields:

- `ResolvedMethod method` — the method, with its parameter types, return type and exception types resolved against the type that contains it. It also exposes the `ExecutableElement` for names, annotations and modifiers.
- `Receiver receiver` — an abstraction over the call expression's receiver (e.g. `this`).
- `List<CallParameter> parameters` — the parameters in the order of the declaration (see `expansion-strategy-spi`).
- `Optional<String> unnamed` — why the names of the parameters cannot be used, as a text for an error, or empty if they can.

`MethodCandidate` SHALL NOT carry pre-computed weights; consumers compute weight from the candidate's method and the bridge query.

#### Scenario: MethodCandidate exposes its fields
- **WHEN** a `MethodCandidate` is constructed with a method, a receiver, parameters and a reason
- **THEN** `getMethod()`, `getReceiver()`, `getParameters()` and `getUnnamed()` return those values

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

`MethodCandidate.method` SHALL be the source for the nullness of the result of a callable method. When `MethodCallBridge` produces a callable-method `Rule`, it SHALL give the nullness of the result through the type-query seam. It SHALL use the resolved return type, with the method as the scope. This includes the nullness of each type argument (see the `nullability` capability). `MethodCandidate` SHALL NOT have a field for the nullness of the result.

When percolate collects the callable methods, it SHALL resolve each parameter to a `TypeUse`, which includes its nullness. It SHALL use the resolved type of the parameter and its declaration. `MethodCandidate.parameters` SHALL give this `TypeUse`. `MethodCallBridge` SHALL use it for the premise of the parameter, and SHALL NOT ask for the nullness of a parameter.

#### Scenario: MethodCandidate exposes ExecutableElement unchanged
- **WHEN** the source of `MethodCandidate` is inspected
- **THEN** it exposes exactly the four fields `method`, `receiver`, `parameters` and `unnamed`, with the accessors that Lombok generates
- **AND** it has no field for the nullness of the result, and no `producedFrom` field

#### Scenario: Bridge derives return-type nullability from MethodCandidate.method
- **WHEN** `MethodCallBridge` produces a callable-method `Rule` for a `MethodCandidate`
- **THEN** the nullness of the result of the rule is the nullness of the return position of that method, as the `nullability` capability defines it

#### Scenario: A parameter that can be null
- **WHEN** a callable method has the parameter `@Nullable String name`
- **THEN** the `TypeUse` of this parameter in `MethodCandidate.parameters` is `NULLABLE`
- **AND** the premise that `MethodCallBridge` produces for it has this `TypeUse`
