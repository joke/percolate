# Spec Delta

## MODIFIED Requirements

### Requirement: A binding names its conversion method

`@Map` SHALL have an optional member `using` that contains a method name. If it is written, the target SHALL get its value from a call of a method with that name. No other route SHALL supply the value, independent of cost. If the method also declares branches for subtypes, this SHALL apply to each value without a branch. Percolate MAY convert the source before the call and the result after the call.

#### Scenario: A method with equal source and target types
- **WHEN** a binding declares `using = "upper"` and the mapper has `String upper(String s)`
- **THEN** the generated code calls `upper`, although a direct assignment is possible

#### Scenario: One of two equal methods
- **WHEN** `a(UUID)` and `b(UUID)` both return `String`, and the binding declares `using = "b"`
- **THEN** the generated code calls `b`, and no ambiguity is reported

#### Scenario: Conversions around the call
- **WHEN** the source needs a conversion to the parameter type, or the result needs a conversion to the target type
- **THEN** the generated code contains that conversion and the named call

#### Scenario: Other bindings are not affected
- **WHEN** a different binding of the same types has no `using`
- **THEN** the usual selection applies to that binding

#### Scenario: Branches for subtypes
- **WHEN** a method declares a branch for `DogDto` and `@Map(source = "pet", using = "unknown")`
- **THEN** a `DogDto` uses the branch, and each other value goes to `unknown`
