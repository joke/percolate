# Spec Delta

## MODIFIED Requirements

### Requirement: The manual shows how a target is built

The manual SHALL have one page that shows the forms of construction in their order, the rule for completeness, and `@Ignore`. It SHALL show a compiled example with its generated code for a record, a constructor with setters and a bean. It SHALL link to the pages for builders and setters, which SHALL do the same. These pages SHALL be a part of `strategies-builtin`. The migration page SHALL show a mapper with a forgotten property, and a class whose form changes.

#### Scenario: A reader forgets a property
- **WHEN** a reader gets the error for a property without a supply
- **THEN** the page shows both solutions

#### Scenario: The first example of the manual
- **WHEN** a reader copies the first example of the manual
- **THEN** it compiles

### Requirement: The manual documents the mapping of equal names

The manual SHALL have a page for `@MapAll` in the module of its reader, next to the page for `@Map`. It SHALL show compiled examples with their generated code for one source, for two sources with a resolved duplicate, and for a nested target. Each page that says that percolate does not map by name SHALL name `@MapAll` as the declaration for it.

#### Scenario: A class gets a new property
- **WHEN** a reader wants to know what occurs if a class gets a new property
- **THEN** the page says for the source and for the target if the mapper compiles, and which value is used

#### Scenario: A duplicate
- **WHEN** a reader gets the error for a property with two sources
- **THEN** the page shows the `@Map` that resolves it, and says why the order does not decide

#### Scenario: The limits
- **WHEN** a reader reads the page
- **THEN** it says that nested objects are not filled, and that the check of the source is off by default, with a link to its page

## ADDED Requirements

### Requirement: The manual documents unmapped properties

The manual SHALL have one page for both sides. It SHALL show the levels with their defaults, the places that set them in their order, and `@Ignore` with a compiled example. It SHALL say what counts as a property of a source and when it is read.

#### Scenario: A source of a library
- **WHEN** a reader wants to know if a library adds a field to a source
- **THEN** the page shows how to set the level for one method, and what the error looks like

#### Scenario: An object that a path goes through
- **WHEN** a reader maps `order.customer.id` and wants a check of the other properties of the customer
- **THEN** the page says that they are not checked, and shows `@MapAll(source = "order.customer")` as the way to check them

#### Scenario: The limits
- **WHEN** a reader reads the page
- **THEN** it says that a method that gets a complete object hides new fields, that a calculated value is never asked for, and that a field with a different name than its accessor, as in a Protobuf message, is not found

#### Scenario: The errors for a wrong name
- **WHEN** a reader gets an error for an `@Ignore`
- **THEN** the page gives the reason for each case, and says that the level has no effect on it
