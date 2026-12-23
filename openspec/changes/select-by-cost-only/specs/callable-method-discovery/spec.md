# Spec Delta

## ADDED Requirements

### Requirement: The index contains equal methods of different types

The index SHALL contain each callable method of the mapper and of its used types, also if two methods have the same parameter types and return type. Discovery SHALL NOT select between methods.

#### Scenario: The mapper and a used type have the same signature
- **WHEN** the mapper and a used type each have a method from `Customer` to `CustomerView`
- **THEN** `producing(<CustomerView>)` returns both candidates

#### Scenario: An inherited method exists one time
- **WHEN** a used type inherits a method through two interfaces
- **THEN** the index contains one candidate for it
