# Spec Delta

## ADDED Requirements

### Requirement: A method can be called only by its name

An author SHALL be able to put `@OnlyByName` on a method of the mapper or of a used type. Percolate SHALL then never select this method because of its types: not for a pair, not as a step of a chain, not as a method that fits, and not for an element. The method SHALL exclude no conversion and SHALL be no part of an ambiguity. A `using` with its name SHALL call it as each other method. Percolate SHALL still generate the body of an abstract method with it.

#### Scenario: Not found by its types
- **WHEN** a mapper has `@OnlyByName default String shortId(UUID id)`, and a `UUID` feeds a `String` without a `using`
- **THEN** the generated code uses the built-in conversion

#### Scenario: Named with using
- **WHEN** a binding of the same mapper has `using = "shortId"`
- **THEN** the generated code calls `shortId`

#### Scenario: Two methods for one pair
- **WHEN** a mapper has `C one(A a)` and `@OnlyByName C two(A a)`, and an `A` feeds a `C`
- **THEN** the generated code calls `one`, without an ambiguity

#### Scenario: A method of a used type
- **WHEN** a method of a used type has the annotation
- **THEN** it is not found by its types, also if the type is in a different module

#### Scenario: A method that percolate generates
- **WHEN** an abstract method `C summary(A a)` has the annotation, and a different method maps a `List<A>` to a `List<C>`
- **THEN** percolate generates `summary`, and the elements do not use it

#### Scenario: The first method of a reverse
- **WHEN** the abstract method `C map(A a)` has the annotation, and `@Reverse A back(C c)` is in the mapper
- **THEN** percolate takes the declarations from `map`

#### Scenario: Two inherited declarations
- **WHEN** two supertypes declare the same method, and only one of them has the annotation
- **THEN** the compilation fails as for a different `@Map`
