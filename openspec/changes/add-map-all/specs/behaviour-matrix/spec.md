# Spec Delta

## ADDED Requirements

### Requirement: The matrix covers mappings of equal names

The matrix SHALL contain rows for a `@MapAll` with each form of construction, with a `@Map` and with an `@Unset` for one property, with a nested target, and with two sources. For a duplicate between two sources, it SHALL contain a row with a declaration that resolves it and a row without one.

#### Scenario: The same result as single declarations
- **WHEN** one row uses `@MapAll`, and a second row uses a `@Map` for each property
- **THEN** both rows expect the same value

#### Scenario: Two sources with one equal name
- **WHEN** two parameters and the target have `id`
- **THEN** a row without a `@Map` for `id` expects "refused", also with the two `@MapAll` in the opposite order
