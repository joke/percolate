# Spec Delta

## MODIFIED Requirements

### Requirement: One built-in reader for each annotation

`strategies-builtin` SHALL ship exactly seven readers, one per annotation: a `@Map`/`@MapList` reader, a
`@MapAll`/`@MapAllList` reader, a
`@MapEnum`/`@MapEnumList` reader, a `@MapSubtype`/`@MapSubtypeList` reader, an
`@Ignore`/`@IgnoreList` reader, an `@Unmapped` reader, and an `@Ambient` reader. Each SHALL live in the feature package of the
strategies it serves.

#### Scenario: One reader per annotation
- **WHEN** the built-in readers are enumerated
- **THEN** exactly seven are registered, reading `@Map`, `@MapAll`, `@MapEnum`, `@MapSubtype`, `@Ignore`, `@Unmapped`, and `@Ambient` respectively

#### Scenario: A reader ships beside its strategies
- **WHEN** the `@MapEnum` reader is located
- **THEN** it resides in the same package as `EnumConversion`

## ADDED Requirements

### Requirement: A reader can read the mapper type

Percolate SHALL give the type with `@Mapper` to each reader one time. A reader SHALL be able to declare there only a level for unmapped properties, or reject what the author wrote. A reader that does not use the type SHALL work without a change. The `processor` module SHALL NOT read an annotation for a level itself.

#### Scenario: A level at the mapper
- **WHEN** a mapper type has `@Unmapped(source = ERROR)`
- **THEN** the reader of `@Unmapped` declares the level, and it applies to each method without a level of its own

#### Scenario: A reader of a third party
- **WHEN** a reader reads only methods
- **THEN** it compiles without a method for the mapper type

### Requirement: A reader declares levels and ignored properties

A reader SHALL be able to declare for a method a level for each side, a target path that is ignored, and a source path that is ignored. If two inherited declarations of one method differ in one of them, this SHALL be the same error as for a different `@Map`.

#### Scenario: Two supertypes with a different level
- **WHEN** two supertypes declare the same method, one with `@Unmapped(source = ERROR)` and one without it
- **THEN** the compilation fails as for a different `@Map`
