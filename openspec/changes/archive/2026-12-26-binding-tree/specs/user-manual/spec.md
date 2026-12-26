# Spec Delta

## ADDED Requirements

### Requirement: The manual shows how a target is built

The manual SHALL have one page that shows the forms of construction in their order, the rule for completeness, and `@Unset`. It SHALL show a compiled example with its generated code for a record, a constructor with setters and a bean. The pages for builders and for setters, to which it links, SHALL do the same for each builder convention and for beans with setters. These pages SHALL be a part of the module `strategies-builtin`. The migration page SHALL show a mapper with a forgotten property, and a class whose form changes.

#### Scenario: A reader forgets a property
- **WHEN** a reader gets the error for a property without a supply
- **THEN** the page shows both solutions

#### Scenario: The first example of the manual
- **WHEN** a reader copies the first example of the manual
- **THEN** it compiles

## REMOVED Requirements

### Requirement: The compile-time switches reference documents construction.preference
**Reason**: The option does not exist.
**Migration**: See "The manual shows how a target is built".


### Requirement: The manual documents builder assembly with a worked example per convention
**Reason**: The page describes `construction.preference`, and that properties without a binding are ignored.
**Migration**: See "The manual shows how a target is built".

### Requirement: The manual documents setter assembly with a worked example
**Reason**: The page describes `construction.preference`, and that properties without a binding are ignored.
**Migration**: See "The manual shows how a target is built".
