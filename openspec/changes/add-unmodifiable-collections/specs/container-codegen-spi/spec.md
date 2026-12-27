# Spec Delta

## ADDED Requirements

### Requirement: A sequence gets the complete target

Each operation of a sequence that creates a value SHALL get the complete type of the target: the operation that closes a mapping, the one that wraps one value, and the one that copies. The sequence SHALL decide from it if the result can be changed. A sequence that ignores the mark SHALL work as before.

#### Scenario: The built-in list
- **WHEN** the built-in list closes a mapping, wraps a value or copies for a target that is marked as unmodifiable
- **THEN** each of the three results refuses a change

#### Scenario: A sequence of a third party
- **WHEN** a sequence of a third party does not examine the mark
- **THEN** a target with a mark compiles as without the mark
