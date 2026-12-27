# Spec Delta

## MODIFIED Requirements

### Requirement: The matrix covers mappings of equal names

The matrix SHALL contain rows for a `@MapAll` with each form of construction, with a `@Map` and with an `@Ignore` for one property, with a nested target, and with two sources. For a duplicate between two sources, it SHALL contain a row with a declaration that resolves it and a row without one.

#### Scenario: The same result as single declarations
- **WHEN** one row uses `@MapAll`, and a second row uses a `@Map` for each property
- **THEN** both rows expect the same value

#### Scenario: Two sources with one equal name
- **WHEN** two parameters and the target have `id`
- **THEN** a row without a `@Map` for `id` expects "refused", also with the two `@MapAll` in the opposite order

## ADDED Requirements

### Requirement: The matrix covers unmapped properties

The matrix SHALL contain rows for each side with each level, set by the option, by the mapper and by the method. For the source, it SHALL contain rows for a record, a class with getters, a class with public fields, an interface and a class with a superclass. Each row SHALL state if the mapper is refused, has a warning, or has no message.

#### Scenario: The same mapper with each level
- **WHEN** three rows differ only in the level of the source, and nothing reads one property
- **THEN** the rows expect "refused", a warning and no message, and the two generated mappers give the same value

#### Scenario: A property that is left out
- **WHEN** a row adds an `@Ignore` for the property
- **THEN** the row expects no message at each level
