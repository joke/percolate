# Spec Delta

## ADDED Requirements

### Requirement: The matrix covers changes of a result

The matrix SHALL contain rows that change the returned collection. It SHALL run them for `List`, `Set`, `Collection` and `Map`, each with a copy, with a conversion and, for a `List` and a `Set`, with one wrapped value. It SHALL run each of them without a mark and with a mark for unmodifiable.

#### Scenario: Without a mark
- **WHEN** a row adds an element to a result without a mark
- **THEN** the row expects that the change is accepted, for each route

#### Scenario: With a mark
- **WHEN** a row adds an element to a result that is marked as unmodifiable
- **THEN** the row expects that the change is refused, for each route

#### Scenario: A later change of the source
- **WHEN** a row changes the source after the mapping
- **THEN** the row expects that the result stays as it was
