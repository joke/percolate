# Spec Delta

## ADDED Requirements

### Requirement: The matrix covers an object laid over a second one

The matrix SHALL contain rows for a `@MapAll` with an `over` for each form of construction, for a nested target, and for a `null` in the patch. It SHALL contain a row for a name that is different in the two objects with the `@Map` for it, and the row without this `@Map`.

#### Scenario: The same result as single declarations
- **WHEN** one row uses an `over`, and a second row uses a `@Map` for each property
- **THEN** both rows expect the same value

#### Scenario: The opposite order
- **WHEN** a row has the two parameters in the opposite order
- **THEN** it expects the same value

#### Scenario: A different name
- **WHEN** the patch has `surname`, and the target has `lastName`
- **THEN** the row with a `@Map` expects the `surname` of the patch, and the row without it expects "refused"

#### Scenario: A null in the patch
- **WHEN** the patch has `null` for a property that can be `null` in the target, and the current object has a value
- **THEN** the row expects `null`
