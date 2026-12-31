# Spec Delta

## ADDED Requirements

### Requirement: A built-in accessor states the member that it reads

Each `Read` of `GetterPathResolver`, `MethodPathResolver` and `FieldPathResolver` SHALL state the method or the field that its code reads. An error about this read SHALL stand at the declaration of this member.

#### Scenario: A property with a getter
- **WHEN** the segments `name` and `getName` are read from a class with `getName()`
- **THEN** both reads state the same method

#### Scenario: A property with a getter and a field
- **WHEN** the segment `name` is read from a class with `getName()` and a public field `name`
- **THEN** one read states the method, and one states the field

#### Scenario: A value after an absent parent
- **WHEN** the segment `name` is read from a parent that can be absent
- **THEN** the result of the read is `NULLABLE`, and the read states the same member as for a present parent
