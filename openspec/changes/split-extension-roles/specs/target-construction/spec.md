# Spec Delta

## ADDED Requirements

### Requirement: The error for a type without a form names each form

If no form of construction applies to a target, and the class itself does not prevent its creation, the error SHALL contain the reason of each form that gives one. A form of a third party SHALL be able to give a reason. A form that applies SHALL NOT be affected by the reason of a different form.

#### Scenario: Only the built-in forms
- **WHEN** an enum is the target of declared properties, so that no built-in form applies
- **THEN** the error says that it has no builder, that it is no record, and that it has no accessible constructor

#### Scenario: A form of a third party
- **WHEN** a third party adds a form for a static method `of`, and a class has no form
- **THEN** the error also contains the reason of this form
