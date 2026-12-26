# Spec Delta

## ADDED Requirements

### Requirement: One method from two super-types is one method

If two super-types of a mapper declare the same abstract method, percolate SHALL generate it one time.

#### Scenario: Two interfaces
- **WHEN** a mapper extends two interfaces that both declare `B map(A a)`
- **THEN** the mapper compiles with one method `map`

### Requirement: A method without support is refused with a reason

An abstract method with type parameters, an abstract method that returns `void`, and a mapper with type parameters SHALL be compile errors that name the reason.

#### Scenario: A generic method
- **WHEN** a mapper declares `<X> List<X> copy(List<X> s)`
- **THEN** the compilation fails, and the error states that a mapper method cannot have type parameters

### Requirement: A missing conversion names an unusable method

If a conversion is missing and a method of the mapper or of a used type would give it, but the generated class cannot call that method, the error SHALL name the method and the reason (private, static, or not visible).

#### Scenario: A private method
- **WHEN** `String map(Integer a)` has only `private String conv(Integer a)`
- **THEN** the error says that `conv` is private
