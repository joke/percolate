# Spec Delta

## ADDED Requirements

### Requirement: A type variable takes the nullness of its match

A type variable SHALL take the type and the nullness of the part of the source that it matches. The element in the child scope SHALL have this nullness. A bound of the variable SHALL see both.

#### Scenario: A nullable element
- **WHEN** a mapping with the source `Stream<A>` matches a `Stream<@Nullable Person>`
- **THEN** the child scope maps a `@Nullable Person`

#### Scenario: The same variable two times
- **WHEN** a variable matches `String` in one place and `@Nullable String` in a second place
- **THEN** the match fails

### Requirement: A template matches the supertype of a source

If a source is a subtype of the type that a template names, the template SHALL match the source as this supertype.

#### Scenario: A list class
- **WHEN** a mapper declares `List<B> m(ArrayList<A> s)` and a conversion from `A` to `B` exists
- **THEN** the generated code is the same as for a `List<A>`

#### Scenario: A class with a fixed element type
- **WHEN** `People implements List<Person>` feeds a `Set<PersonView>` and a conversion from `Person` exists
- **THEN** the generated code converts each person
