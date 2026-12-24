# Spec Delta

## ADDED Requirements

### Requirement: The method with the more specific parameter wins

If more than one method accepts the source and gives the target with the same number of steps, the method SHALL win whose parameter is a subtype of the parameters of the others. If no parameter is a subtype of the other one, the processor SHALL report the ambiguity.

#### Scenario: A general and a specific parameter
- **WHEN** `Integer a(Object o)` and `Integer b(CharSequence s)` can convert a `String`
- **THEN** the generated code calls `b`, in each order of the declarations

#### Scenario: The exact type
- **WHEN** `Integer a(CharSequence s)` and `Integer b(String s)` can convert a `String`
- **THEN** the generated code calls `b`

#### Scenario: Unrelated parameters
- **WHEN** `Integer a(CharSequence s)` and `Integer b(Comparable<String> s)` can convert a `String`
- **THEN** the compilation fails with the error for an ambiguity

#### Scenario: A general method and a container
- **WHEN** `Integer f(Object o)` exists, and a `List<String>` feeds a `List<Integer>`
- **THEN** the generated code calls `f` for each element, and not for the list

#### Scenario: A more specific method that does not accept the source
- **WHEN** `Integer a(Number n)` and `Integer b(Integer i)` exist, and the source is a `Long`
- **THEN** the generated code calls `a`

## MODIFIED Requirements

### Requirement: MethodCandidate is the nullability source for callable methods

`MethodCandidate.method` SHALL be the authoritative source for callable-method nullability derivation. When `MethodCallBridge` produces a callable-method `OperationSpec`, it SHALL derive the produced value's `Nullability` via the type-query seam, from the resolved return type, the declared return type and the method as the scope, including the nullness of each type argument (see the `nullability` capability). No nullness field is added to `MethodCandidate`.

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
