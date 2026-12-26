# Spec Delta

## ADDED Requirements

### Requirement: One method from two super-types is one method

If two super-types of a mapper declare the same abstract method, percolate SHALL generate it one time. It SHALL implement the one declaration that satisfies all of them: its result fits each declared result by type and nullness, it takes each value that a declaration takes, and it declares no checked exception that another declaration does not allow. If no declaration does this, or if the declarations have different mapping declarations (what the directive readers find), this SHALL be a compile error.

#### Scenario: Two interfaces
- **WHEN** a mapper extends two interfaces that both declare `B map(A a)`
- **THEN** the mapper compiles with one method `map`

#### Scenario: One declaration throws less
- **WHEN** `map` throws `IOException` in one interface and nothing in the other
- **THEN** the generated `map` declares no checked exception

#### Scenario: No declaration satisfies all
- **WHEN** `map` throws `IOException` in one interface and `InterruptedException` in the other
- **THEN** the compilation fails, and the error states that two supertypes declare the method

#### Scenario: Different annotations
- **WHEN** only one of the two declarations has a `@Map` annotation
- **THEN** the compilation fails, and the error states that the declarations are different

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
