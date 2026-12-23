# Spec Delta

## MODIFIED Requirements

### Requirement: The methods of the mapper itself have precedence

If two available methods have the same parameter types in the same order and the same return type, the usual cost SHALL decide first. At equal cost, a method of the mapper itself SHALL win over a method of a used type, and between used types the type that is first in `uses` SHALL win. Two equal methods of one type SHALL be an ambiguity. The method name SHALL NOT have an effect.

#### Scenario: The mapper and a used type have the same signature
- **WHEN** the mapper and a used type each have a method from `Customer` to `CustomerView`
- **THEN** the generated code calls the method of the mapper

#### Scenario: The method of the mapper is abstract
- **WHEN** the mapper declares an abstract method from `Customer` to `CustomerView` and a used type has a method with the same types
- **THEN** percolate generates the body of the abstract method and does not delegate it to the used type

#### Scenario: Two used types have the same signature
- **WHEN** `uses = {First.class, Second.class}` and both types have a method from `Customer` to `CustomerView`
- **THEN** the generated code calls the method of `First`

#### Scenario: Two methods have different names
- **WHEN** the mapper has `toView(Customer)`, a used type has `map(Customer)`, and both return `CustomerView`
- **THEN** the generated code calls `toView`

#### Scenario: One used type has two equal methods
- **WHEN** a used type has two methods from `Customer` to `CustomerView`, and the mapper has none
- **THEN** the compilation fails and the error names both methods

#### Scenario: Only the used method satisfies the target
- **WHEN** the own method returns `@Nullable CustomerView`, the used method returns `CustomerView`, and the target is non-null
- **THEN** the generated code calls the method of the used type
