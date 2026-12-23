# Spec Delta

## ADDED Requirements

### Requirement: One value becomes a stream in one step

A strategy SHALL offer `Stream.of(x)` for a `NON_NULL` value and `Stream.ofNullable(x)` for a different value, if the demand is a `Stream` of the type of the value. It SHALL weigh less than each route through a `List`, a `Set` or an `Optional`.

#### Scenario: A value that is never null
- **WHEN** a `NON_NULL` `String` source feeds a `Stream<String>` slot
- **THEN** the generated code is `Stream.of(s)`

#### Scenario: A value that can be null
- **WHEN** a `@Nullable String` source feeds a `Stream<String>` slot
- **THEN** the generated code is `Stream.ofNullable(s)`, and no `null` check that throws is generated

### Requirement: A conversion of an element stays in the container of the source

If a conversion can run in the container of the source or after the change to a stream, with the same number of steps, it SHALL run in the container of the source. If `map` and `flatMap` need the same number of steps, `map` SHALL win, so that the structure of the source stays.

#### Scenario: An optional value becomes a set
- **WHEN** an `Optional<UUID>` source feeds a `Set<String>` slot, and a conversion from `UUID` to `String` exists
- **THEN** the generated code converts with `Optional.map` before it makes the stream

#### Scenario: Nested containers keep their structure
- **WHEN** a `List<List<UUID>>` source feeds a `List<List<String>>` slot
- **THEN** the generated code contains no `flatMap`
