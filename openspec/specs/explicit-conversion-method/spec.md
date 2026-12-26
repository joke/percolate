# explicit-conversion-method Specification

## Purpose

Defines how the author of a mapper names the conversion method for one binding with `@Map(using = "...")`: which methods are candidates, how the source becomes the argument, how null, defaults and options apply, and which declarations are errors.

## Requirements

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

### Requirement: All callable methods are candidates by name

The candidates SHALL be all methods with that name that percolate can call: methods of the mapper itself, inherited methods, and methods of used types. `@Ambient` parameters SHALL be supplied as in each other call. A candidate SHALL have exactly one parameter without `@Ambient`. If more than one candidate exists, the one with the exact parameter type SHALL win, then the most specific one that fits as in Java. Of two candidates with the same parameter type, the method of the mapper SHALL win over a used type, and an earlier used type over a later one. Candidates that are equally specific and have different parameter types SHALL be an ambiguity. If no candidate accepts the source directly, more than one candidate with a solution SHALL be an ambiguity, independent of cost. A method SHALL NOT be called by itself with its complete source.

#### Scenario: A method of a used type
- **WHEN** a used type has the only method with the name
- **THEN** the generated code calls it on the field of that type

#### Scenario: Overloads
- **WHEN** the mapper has `text(UUID)` and `text(Integer)`, and the source is a `UUID`
- **THEN** the generated code calls `text(UUID)`

#### Scenario: Two methods with the same parameter type
- **WHEN** the mapper and a used type each have `upper(String)`
- **THEN** the generated code calls the method of the mapper

#### Scenario: Unrelated parameter types
- **WHEN** `both(Serializable)` and `both(CharSequence)` accept a `String` source
- **THEN** the compilation fails, and the error names both methods

#### Scenario: A method that cannot be called
- **WHEN** the only method with the name is private, static or not visible to the generated class
- **THEN** the error gives this reason

#### Scenario: A checked exception
- **WHEN** the named method declares a checked exception that the mapper method does not declare
- **THEN** the compilation fails with the error for a checked exception

#### Scenario: Two inherited declarations with a different using
- **WHEN** two supertypes declare the same method with different `using` values
- **THEN** the compilation fails

#### Scenario: An overloaded setter
- **WHEN** the target has `setV(String)` and `setV(Integer)`, and the named method returns `Integer`
- **THEN** the generated code calls `setV(Integer)`

#### Scenario: Overloads of super-types
- **WHEN** the mapper has `text(Number)` and `text(Object)`, and the source is an `Integer`
- **THEN** the generated code calls `text(Number)`

#### Scenario: A primitive source
- **WHEN** the mapper has `f(Object)` and `f(long)`, and the source is an `int`
- **THEN** the generated code calls `f(long)`

#### Scenario: Recursion on the result
- **WHEN** the named method takes the complete source, and its result can only become the target through a second call of the same method
- **THEN** the compilation fails, and the error names the method

#### Scenario: Recursion
- **WHEN** `V map(N n)` has a binding from `n.next` with `using = "map"`
- **THEN** the generated code calls `map` with the next value

#### Scenario: Recursion on the complete parameter
- **WHEN** a binding with the source `n` names the enclosing method in `using`, and the types fit
- **THEN** the compilation fails with the message about an endless call

#### Scenario: Two methods that name each other
- **WHEN** two methods name each other in `using`, and each gives its complete parameter
- **THEN** the compilation fails with one error that names both methods

### Requirement: Null, defaults and options apply to the argument

A `defaultValue`, a `format` and a `zone` of the binding SHALL apply between the source and the argument of the method. If the source can be absent, the parameter does not accept `null` and the target accepts absence, an absent source SHALL give an absent target without a call.

#### Scenario: A default
- **WHEN** the binding declares `using = "upper"` and `defaultValue = "x"`, and the source is `null`
- **THEN** the generated code calls `upper` with `"x"`

#### Scenario: A nullable source and a nullable target
- **WHEN** the source is `null` and the parameter of the method is non-null
- **THEN** the target is `null`, and the method is not called

#### Scenario: A method that accepts null
- **WHEN** the parameter of the method is `@Nullable`
- **THEN** the generated code calls the method also for `null`

#### Scenario: A method whose result can be null
- **WHEN** the named method returns `null` or an empty value, and the target is `@Nullable` or a presence type
- **THEN** the target is absent

#### Scenario: A method whose result can be null and a non-null target
- **WHEN** the named method has a `@Nullable` result, and the target does not accept `null`
- **THEN** the compilation fails, and the error names the result of the method

#### Scenario: A nullable source and a non-null target
- **WHEN** the source is `@Nullable`, the parameter and the target are non-null, and the binding has no default
- **THEN** the compilation fails with the error for a null contradiction

### Requirement: A named list method converts a list

`using` SHALL name a method for the complete value, not for each element. For a different element conversion, the author SHALL declare a method that converts the list.

#### Scenario: A list method
- **WHEN** a binding of a list declares `using = "fullNames"` and the mapper has `List<String> fullNames(List<Person> p)`
- **THEN** the generated code calls `fullNames` with the list of the source and not with a copy

#### Scenario: An element method
- **WHEN** a binding from `List<Person>` to `List<String>` declares `using = "fullName"` and the only method with that name takes a `Person`
- **THEN** the compilation fails, and the error names `fullName`

### Requirement: Incorrect using declarations are errors

The processor SHALL report an error for each of these cases: `using` without a `source`, `using` with a `constant`, an empty name, `using` on a target that also has nested targets, and a name for which no candidate fits. The error SHALL be positioned at the declaration and SHALL name the method.

#### Scenario: The name does not exist
- **WHEN** no callable method has the name
- **THEN** the error states that no method with this name exists, and proposes a similar name if there is one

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
