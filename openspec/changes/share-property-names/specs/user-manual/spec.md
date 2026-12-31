# Spec Delta

## ADDED Requirements

### Requirement: The migration page names a method with is and a result that is no boolean

The migration page SHALL say that a method such as `String isOpen()` is a property with the name `isOpen`, that the check for unread source properties asks for it, and how to solve the new message.

#### Scenario: A new message
- **WHEN** a mapper with the level `ERROR` gets the new message that nothing reads `person.isOpen`
- **THEN** the migration page gives the reason, and shows a `@Map` and an `@Ignore`
