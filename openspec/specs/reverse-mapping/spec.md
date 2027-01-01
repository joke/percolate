# reverse-mapping Specification

## Purpose

Defines how a mapper method derives its declarations from the method of the opposite direction, so that an author writes a rename, a path or an enum entry one time.

## Requirements

### Requirement: A method declares that it is a reverse

An abstract method with `@Reverse` SHALL take the declarations of its first method, in the opposite direction. The name of the first method SHALL be optional. The result SHALL be the same as if the author wrote the derived declarations at the method.

#### Scenario: A rename
- **WHEN** `toDto` has `@Map(target = "surname", source = "person.lastName")`, and `@Reverse Person fromDto(PersonDto dto)` is declared
- **THEN** the generated `fromDto` sets `lastName` from `dto.surname`

#### Scenario: A method with a body
- **WHEN** a `default` method has `@Reverse`
- **THEN** the compilation fails, because the declaration has no effect

### Requirement: The first method is a candidate

A candidate SHALL be an abstract method of the mapper, declared or inherited, without `@Reverse`, whose source type is the return type of the reverse method and whose return type is its source type. Each of the two methods SHALL have exactly one parameter that is not `@Ambient`. A method of a type in `uses` SHALL NOT be a candidate.

#### Scenario: One candidate without a name
- **WHEN** one method is a candidate, and `@Reverse` has no name
- **THEN** this method is the first method

#### Scenario: An inherited candidate
- **WHEN** the only candidate is declared in a supertype with type variables that the mapper binds
- **THEN** it is the first method

#### Scenario: No candidate
- **WHEN** no method is a candidate
- **THEN** the compilation fails, and the error says which types a first method must have

#### Scenario: Several candidates without a name
- **WHEN** `toDto` and `toSummary` are candidates, and `@Reverse` has no name
- **THEN** the compilation fails, and the error names both methods and asks for a name

#### Scenario: A name selects
- **WHEN** `toDto` and `toSummary` are candidates, and the method has `@Reverse("toSummary")`
- **THEN** `toSummary` is the first method

#### Scenario: A named method that is not a candidate
- **WHEN** the named method does not exist, has a body, has `@Reverse`, has two sources, or has different types
- **THEN** the compilation fails, and the error says which of these applies

#### Scenario: Two overloads with the name
- **WHEN** two candidates have the given name
- **THEN** the compilation fails

### Requirement: A line with a source is exchanged

For each `@Map` of the first method with a source that starts at its parameter, the reverse method SHALL get a line whose target is that source path without the parameter, and whose source is the target path below its own parameter.

#### Scenario: A nested path
- **WHEN** the first method has `@Map(target = "city", source = "person.address.city")`
- **THEN** the reverse method maps `dto.city` to `address.city`

#### Scenario: A default value
- **WHEN** the first method has a line with `defaultValue`
- **THEN** the derived line has the exchanged source and target, and no default

#### Scenario: Format and zone
- **WHEN** the first method has a line with `format` or `zone`
- **THEN** the derived line has the same `format` and `zone`

#### Scenario: A constant
- **WHEN** the first method has a line with `constant`, and the level of the unread source properties is `ERROR`
- **THEN** no line is derived, and the property of the constant is not reported

#### Scenario: A value of an ambient parameter
- **WHEN** the source of a line starts at an `@Ambient` parameter
- **THEN** no line is derived, and its target property is not reported as unread

### Requirement: A line that cannot be exchanged is an error

The compilation SHALL fail for a line of the first method that has `using`, and for lines whose derived targets are equal or contain each other. The error SHALL stand at `@Reverse` and SHALL name the line of the first method. An own declaration of the reverse method for the target SHALL prevent the error.

#### Scenario: A named method
- **WHEN** the first method has `@Map(target = "name", source = "p.name", using = "trim")`
- **THEN** the compilation fails, and the error asks for an own line for `name`

#### Scenario: One source feeds two targets
- **WHEN** the first method maps `p.name` to `title` and to `label`
- **THEN** the compilation fails, and the error asks for an own line for `name`

#### Scenario: An own line resolves it
- **WHEN** the reverse method has `@Map(target = "name", source = "dto.title")`
- **THEN** the compilation succeeds with this line

### Requirement: An own declaration wins

A `@Map` or `@Ignore(target = ...)` of the reverse method SHALL replace each derived line whose target is equal to its target, contains it or is inside it. An own `@MapAll` SHALL replace a derived one at the same target. An own option SHALL replace a derived option for the same thing.

#### Scenario: An own constant
- **WHEN** the reverse method has `@Map(target = "createdAt", constant = "2026-01-01T00:00:00Z")`, and a line is derived for `createdAt`
- **THEN** the constant applies

#### Scenario: An own enum entry
- **WHEN** the reverse method has a `@MapEnum` for a source constant that a derived entry also has
- **THEN** the own entry applies

### Requirement: A mapping of equal names is reversed

A `@MapAll` of the first method SHALL give a `@MapAll` in the opposite direction. The derived one SHALL NOT copy a property that the first method filled with a constant, with a value from a property with a different name, or not at all because of `@Ignore`.

#### Scenario: Equal names
- **WHEN** the first method has `@MapAll(source = "person")`
- **THEN** the reverse method supplies its open properties from the properties of the DTO with equal names

#### Scenario: A name that the first method gave a different value
- **WHEN** the first method has `@MapAll` and `@Map(target = "name", source = "p.nickname")`, and the source has `name` and `nickname`
- **THEN** `nickname` is set from the DTO property `name`, `name` is not set from it, and `name` is reported as unset

### Requirement: An ignored target is an ignored source

An `@Ignore(target = ...)` of the first method SHALL make the reverse method not report that property as unread. An `@Ignore(source = ...)` SHALL give no derived declaration.

#### Scenario: An ignored target
- **WHEN** the first method has `@Ignore(target = "version")`, and the level of the unread source properties is `ERROR`
- **THEN** the reverse method does not report `version`

#### Scenario: An ignored source
- **WHEN** the first method has `@Ignore(source = "person.password")`, and nothing supplies `password` at the reverse method
- **THEN** the compilation fails, and the error names `password`

### Requirement: Enum entries are exchanged

The `@MapEnum` entries of the first method SHALL be derived with source and target exchanged. If the exchange gives one source constant two targets, the compilation SHALL fail, unless the reverse method has an own entry for that constant. This includes a constant that the first method also reached by its equal name.

#### Scenario: An exchanged entry
- **WHEN** the first method has `@MapEnum(source = "GREY", target = "GRAY")`
- **THEN** the reverse method maps `GRAY` to `GREY`

#### Scenario: Two entries with one target
- **WHEN** two entries of the first method have the target `OTHER`
- **THEN** the compilation fails, and the error names `OTHER`

#### Scenario: An entry and an equal name
- **WHEN** the first method maps `A` to `A` by its name, and `B` to `A` with an entry
- **THEN** the compilation fails, and the error names `A`

### Requirement: Some declarations cannot be reversed

The compilation SHALL fail if the first method has a `@MapSubtype` or a `@MapAll` with `over`, and if two declarations name a reverse for one method. The levels of `@Unmapped` and the names of ambient parameters of the first method SHALL NOT apply to the reverse method.

#### Scenario: Branches
- **WHEN** the first method has `@MapSubtype`
- **THEN** the compilation fails, and the error names `@MapSubtype`

#### Scenario: A second object
- **WHEN** the first method has `@MapAll` with `over`
- **THEN** the compilation fails, and the error says that the mapping reads two objects

#### Scenario: A second object from a third-party annotation
- **WHEN** the reader of a third-party annotation declares a mapping of equal names over a second object, and a method is the reverse of it
- **THEN** the compilation fails, and the error does not name `@MapAll`

#### Scenario: A level
- **WHEN** the first method has `@Unmapped(target = IGNORE)`
- **THEN** the reverse method uses its own level
