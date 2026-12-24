# Spec Delta

## ADDED Requirements

### Requirement: The manual documents the nullness of elements

The manual SHALL state what percolate does with a `null` element for a nullable and for a non-null target element, when it copies a container, and that no element disappears. It SHALL show the method that an author writes to leave out `null` elements, and the method for a type that percolate cannot convert. Each example SHALL be a compiled fixture.

#### Scenario: The reader wants to remove null elements
- **WHEN** a reader looks for a way to leave out the `null` elements of a list
- **THEN** the page shows a conversion method that does it, and the generated code that calls it

#### Scenario: The reader maps a Map
- **WHEN** a reader looks for a `Map` with nullable values and a target with non-null values
- **THEN** the page states that a method is necessary, and shows one

#### Scenario: The reader uses the default nullable
- **WHEN** a reader reads about `percolate.nullness.default=nullable`
- **THEN** the page states that a conversion method without a mark cannot feed a `Flux`, a `Mono` or a non-null element

### Requirement: The manual documents the copy of a container

The manual SHALL list the containers that percolate copies, the class of each copy, the types that it passes on, and that the elements are not copied. It SHALL show the method that an author writes to pass on a container without a copy.

#### Scenario: The reader wants the same list
- **WHEN** a reader looks for a way to pass on a list without a copy
- **THEN** the page shows a method that does it, and the generated code that calls it

### Requirement: The manual documents subtypes

The manual SHALL state that a value of a subtype feeds its supertype, that type arguments are invariant, and which method wins if more than one accepts the source.

#### Scenario: Two methods accept the source
- **WHEN** a reader looks for the method that percolate selects
- **THEN** the page states that the more specific parameter wins, and that two unrelated parameters are an error

## MODIFIED Requirements

### Requirement: The manual gives the migration to explicit nullness

The manual SHALL contain a migration section for release 2.0.0. It SHALL list each mapping that threw or left out elements before and is a compile error now, with its replacement. It SHALL also list the mappings without null marking that are a compile error now, the mappings with a nullable element that are a compile error now, the containers that are copied now, and the new name of the option for additional annotations. For authors of strategies, it SHALL list the removed and the new parts of the SPI.

#### Scenario: The reader migrates a mapper
- **WHEN** a reader looks for a mapper that used `requireNonNull` or `orElseThrow` before
- **THEN** the section shows the conversion method that gives the same behaviour

#### Scenario: The reader migrates code without null marking
- **WHEN** a reader looks for a `@Nullable` value or an `Optional<T>` that feeds a target without null marking
- **THEN** the section states that it is a compile error, and shows the solutions and the option `percolate.nullness.default`

#### Scenario: The reader looks for the previous option
- **WHEN** a reader looks for `percolate.nullable.annotations`
- **THEN** the section gives the new name

#### Scenario: The reader migrates a list with nullable elements
- **WHEN** a reader looks for a `List<@Nullable A>` that feeds a list of non-null elements
- **THEN** the section states that it is a compile error, and shows the solutions

#### Scenario: The reader migrates a strategy
- **WHEN** an author of a strategy looks for `nullnessOf`, `elementNullness` or `DeclaredSource`
- **THEN** the section names the replacement
