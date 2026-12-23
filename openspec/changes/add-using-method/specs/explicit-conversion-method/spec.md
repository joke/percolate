# Spec Delta

## Purpose

Defines how the author of a mapper names the conversion method for one binding with `@Map(using = "...")`: which methods are candidates, how the source becomes the argument, how null, defaults and options apply, and which declarations are errors.

## ADDED Requirements

### Requirement: A binding names its conversion method

`@Map` SHALL have an optional member `using` that contains a method name. If it is written, the target SHALL get its value from a call of a method with that name. No other route SHALL supply the value, independent of cost. Percolate MAY convert the source before the call and the result after the call.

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

### Requirement: All callable methods are candidates by name

The candidates SHALL be all methods with that name that percolate can call: methods of the mapper itself, inherited methods, and methods of used types. `@Ambient` parameters SHALL be supplied as in each other call. If more than one candidate exists, the usual cost and the ambiguity rule SHALL decide.

#### Scenario: A method of a used type
- **WHEN** a used type has the only method with the name
- **THEN** the generated code calls it on the field of that type

#### Scenario: Overloads
- **WHEN** the mapper has `text(UUID)` and `text(Integer)`, and the source is a `UUID`
- **THEN** the generated code calls `text(UUID)`

#### Scenario: Recursion
- **WHEN** `V map(N n)` has a binding from `n.next` with `using = "map"`
- **THEN** the generated code calls `map` with the next value

### Requirement: Null, defaults and options apply to the argument

A `defaultValue`, a `format` and a `zone` of the binding SHALL apply between the source and the argument of the method. If the source is `NULLABLE`, the parameter is `NON_NULL` and the target is `NULLABLE`, a `null` source SHALL give `null` without a call.

#### Scenario: A default
- **WHEN** the binding declares `using = "upper"` and `defaultValue = "x"`, and the source is `null`
- **THEN** the generated code calls `upper` with `"x"`

#### Scenario: A nullable source and a nullable target
- **WHEN** the source is `null` and the parameter of the method is non-null
- **THEN** the target is `null`, and the method is not called

#### Scenario: A method that accepts null
- **WHEN** the parameter of the method is `@Nullable`
- **THEN** the generated code calls the method also for `null`

#### Scenario: A nullable source and a non-null target
- **WHEN** the source is `@Nullable`, the parameter and the target are non-null, and the binding has no default
- **THEN** the compilation fails with the error for a null contradiction

### Requirement: A named list method converts a list

`using` SHALL name a method for the complete value, not for each element. For a different element conversion, the author SHALL declare a method that converts the list.

#### Scenario: A list method
- **WHEN** a binding of a list declares `using = "fullNames"` and the mapper has `List<String> fullNames(List<Person> p)`
- **THEN** the generated code calls `fullNames` with the list

#### Scenario: An element method
- **WHEN** a binding from `List<Person>` to `List<String>` declares `using = "fullName"` and the only method with that name takes a `Person`
- **THEN** the compilation fails, and the error names `fullName`

### Requirement: Incorrect using declarations are errors

The processor SHALL report an error for each of these cases: `using` without a `source`, `using` with a `constant`, an empty name, `using` on a target that also has nested targets, and a name for which no candidate fits. The error SHALL be positioned at the `using` value and SHALL name the method. It SHALL NOT contain an internal name of the argument.

#### Scenario: The name does not exist
- **WHEN** no callable method has the name
- **THEN** the error states that no method with this name exists

#### Scenario: The types do not fit
- **WHEN** a method with the name exists, but its parameter or result cannot be connected to the source and the target
- **THEN** the error names the method, its parameter type and its return type

#### Scenario: The number of parameters is incorrect
- **WHEN** the only method with the name has two parameters without `@Ambient`
- **THEN** the error states that the method must have exactly one mapped parameter

#### Scenario: Using with a constant
- **WHEN** a binding declares `constant` and `using`
- **THEN** the compilation fails

#### Scenario: Using with a nested target
- **WHEN** one binding declares `target = "address"` with `using`, and a different one declares `target = "address.zip"`
- **THEN** the compilation fails
