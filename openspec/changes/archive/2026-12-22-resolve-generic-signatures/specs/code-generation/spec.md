# Spec Delta

## ADDED Requirements

### Requirement: Generated methods use the resolved signature

A generated method SHALL declare the parameter types, the return type and the exception types that result from the type arguments of the mapper. It SHALL NOT refer to a type variable of a supertype.

#### Scenario: Method from a generic interface
- **WHEN** the mapper extends `BaseMapper<Customer, CustomerView>`, which declares `T map(S source)`
- **THEN** the generated class declares `public CustomerView map(Customer source)` with `@Override`

#### Scenario: Method from a generic superclass
- **WHEN** an abstract class mapper extends a generic abstract class with the type arguments `Customer` and `CustomerView`
- **THEN** the generated class overrides the inherited abstract method with these types, and compiles
