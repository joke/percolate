# Spec Delta

## ADDED Requirements

### Requirement: The manual documents nullable conversion results

The nullness page SHALL show a conversion method with a `@Nullable` result that feeds a non-null slot, with a compiled example and its generated output. It SHALL state the effect of a `defaultValue`, and the effect of a `null` result on a list and on an `Optional`.

#### Scenario: The reader finds the guard
- **WHEN** a reader opens the nullness page
- **THEN** it shows the mapper and the generated guard around the call of the conversion method

#### Scenario: The reader finds the element rules
- **WHEN** a reader looks for `null` results in a list
- **THEN** the page states that `List<B>` leaves them out and that `List<@Nullable B>` keeps them
