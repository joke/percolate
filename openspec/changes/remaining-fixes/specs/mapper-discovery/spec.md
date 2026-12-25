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
