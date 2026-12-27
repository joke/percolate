# Spec Delta

## ADDED Requirements

### Requirement: The matrix covers maps

The matrix SHALL contain rows for a `Map` with a different value, a different key and both, with nested containers, with keys and values that can be `null`, with keys that become equal, and with each way to create the class of the result. For a method that takes the complete map, it SHALL contain the row with this method and the row without it.

#### Scenario: Keys that become equal
- **WHEN** the keys `"1"` and `"01"` feed keys of the type `Integer`
- **THEN** a row expects one entry with the value of the last one

#### Scenario: The class of the result
- **WHEN** the target is `Map`, `SortedMap`, `ConcurrentMap`, `LinkedHashMap`, `EnumMap` or an own class
- **THEN** a row for each expects the entries and the class of the result

#### Scenario: A map at each place
- **WHEN** one pair of map types is run as a return value, a property, an element, the content of an `Optional` and the value of a map
- **THEN** each row expects the same converted map

#### Scenario: A method for the complete map
- **WHEN** a mapper has `C one(A)`, and a method from `Map<String, A>` to `Map<String, C>` is added
- **THEN** a row expects the result of this method
