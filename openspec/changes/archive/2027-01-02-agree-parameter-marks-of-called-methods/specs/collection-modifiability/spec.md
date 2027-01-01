# Spec Delta

## ADDED Requirements

### Requirement: All declarations of a called method have the mark of a parameter

If a type inherits one method that percolate can call from two super-types, a mark for unmodifiable at a parameter SHALL count only if each of these declarations has a mark for unmodifiable at the same place. Otherwise the parameter SHALL have no mark there. This SHALL apply to each part of the type of the parameter. It SHALL NOT cause an error or a warning. The names of the super-types SHALL NOT decide what the method gets.

#### Scenario: A mark in one of two declarations
- **WHEN** a used type inherits `Box box(@Unmodifiable List<A> a)` and `Box box(List<A> a)` from two interfaces, and a `Set<A>` feeds `box` with `using`
- **THEN** the method can change the list that it gets, for both orders of the names of the interfaces

#### Scenario: A mark in both declarations
- **WHEN** one interface declares `Box box(@Unmodifiable List<A> a)`, the other one declares `Box box(@Immutable List<A> a)`, and a `Set<A>` feeds `box` with `using`
- **THEN** the method gets a list that refuses each change

#### Scenario: A mark at a part in one of two declarations
- **WHEN** a used type inherits `Box box(List<@Unmodifiable List<A>> a)` and `Box box(List<List<A>> a)`, and a `Set<List<A>>` feeds `box` with `using`
- **THEN** the method can change each inner list that it gets, for both orders of the names of the interfaces

#### Scenario: A method with several parameters
- **WHEN** a used type inherits a method with two parameters from two interfaces, only one of them marks the first parameter, and a mapping with `using` and without `source` converts the argument for it
- **THEN** the method can change the list that it gets, for both orders of the names of the interfaces

#### Scenario: A class and an interface
- **WHEN** a mapper extends a class with `Box box(@Unmodifiable List<A> a)` and implements an interface with `Box box(List<A> a)`, and a `Set<A>` feeds `box` with `using`
- **THEN** the method can change the list that it gets, for both orders of the names

#### Scenario: One declaration
- **WHEN** a used type has the one declaration `Box box(@Unmodifiable List<A> a)`, and a `Set<A>` feeds `box` with `using`
- **THEN** the method gets a list that refuses each change
