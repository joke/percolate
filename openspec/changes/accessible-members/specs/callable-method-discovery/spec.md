# Spec Delta

## ADDED Requirements

### Requirement: Only instance methods that the generated class can call are conversion methods

A private or a static method of the mapper SHALL NOT be a conversion method. The same rule SHALL apply to the mapper, to its super-types and to used types.

#### Scenario: A private helper
- **WHEN** a mapper has a private method `String clean(String s)` and a default method with the same types
- **THEN** the compilation reports no ambiguity, and the private method is never called by the generated code

#### Scenario: A static method of an interface
- **WHEN** a mapper interface has a static method from `A` to `B`, and no other conversion exists
- **THEN** the compilation fails with an error of percolate, and no invalid code is generated
