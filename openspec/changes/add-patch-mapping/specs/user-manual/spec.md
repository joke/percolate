# Spec Delta

## ADDED Requirements

### Requirement: The manual shows how to merge a change into an object

The manual SHALL have a page about an immutable object that gets the values of a patch, in the module of the reader of `@MapAll`. It SHALL start with a table that gives the declaration for each shape of the patch. It SHALL show each case of this table with a compiled example and its generated code.

#### Scenario: Equal names
- **WHEN** a reader has a `Customer` and a `CustomerPatch` that both have `firstName` and `lastName`
- **THEN** the page shows the `@MapAll` with `over`, and which values come from the current object

#### Scenario: One different name
- **WHEN** the patch has `surname` for the `lastName` of the customer
- **THEN** the page shows the additional `@Map`, and the error without it

#### Scenario: A complete nested object
- **WHEN** the patch is an `AddressPatch` with each property of `Customer.address`
- **THEN** the page shows one `@MapAll` for the customer and one with the target `address`, without `over`

#### Scenario: A nested object with more properties
- **WHEN** the address also has a `country`, which the patch does not have
- **THEN** the page shows an `over` for the nested target

#### Scenario: A property that belongs in a nested object
- **WHEN** the patch has `city`, which is a part of `Customer.address`
- **THEN** the page shows the `@Map` for `address.city` and the `@MapAll` for the other parts of the address

#### Scenario: A property of the patch that must not win
- **WHEN** the patch also has an `id` or a `version`
- **THEN** the page shows how the current value stays, and says that `@Ignore(target = "version")` gives the default of the class and not the current value

### Requirement: The page about changes states the rules and the limits

The page SHALL say that the names decide when the mapper is compiled, and that a `null` of the patch is a value. It SHALL say what occurs if a class gets a new property, and that a collection of the patch replaces the complete collection. It SHALL say that percolate has no delta updates, and give the reason.

#### Scenario: A delta update
- **WHEN** a reader has a patch in which an absent value means "not changed"
- **THEN** the page says that percolate cannot know if an absent value was removed or not sent, and shows a method that `using` names for one property

#### Scenario: A new property
- **WHEN** a reader wants to know what occurs if the patch, the customer or both get a new property
- **THEN** a table gives for each case if the mapper compiles, and which value is used

#### Scenario: A value that is not accepted
- **WHEN** a property is `@Nullable` in the patch only
- **THEN** the page shows the error and the solutions

#### Scenario: Lombok
- **WHEN** a reader uses Lombok for the class of the patch
- **THEN** the page says to put Lombok before percolate on the processor path, and what can occur in the other order

## MODIFIED Requirements

### Requirement: The manual documents the mapping of equal names

The manual SHALL have a page for `@MapAll` in the module of its reader, next to the page for `@Map`. It SHALL show compiled examples with their generated code for one source, for two sources with a resolved duplicate, and for a nested target. It SHALL describe each member, also `over`. Each page that says that percolate does not map by name SHALL name `@MapAll` as the declaration for it.

#### Scenario: A class gets a new property
- **WHEN** a reader wants to know what occurs if a class gets a new property
- **THEN** the page says for the source and for the target if the mapper compiles, and which value is used

#### Scenario: A duplicate
- **WHEN** a reader gets the error for a property with two sources
- **THEN** the page shows the `@Map` that resolves it, says why the order does not decide, and refers to the page about changes for an object that always wins

#### Scenario: The limits
- **WHEN** a reader reads the page
- **THEN** it says that nested objects are not filled, and that the check of the source is off by default, with a link to its page

### Requirement: The manual documents unmapped properties

The manual SHALL have one page for both sides. It SHALL show the levels with their defaults, the places that set them in their order, and `@Ignore` with a compiled example. It SHALL say what counts as a property of a source and when it is read.

#### Scenario: A source of a library
- **WHEN** a reader wants to know if a library adds a field to a source
- **THEN** the page shows how to set the level for one method, and what the error looks like

#### Scenario: An object that a path goes through
- **WHEN** a reader maps `order.customer.id` and wants a check of the other properties of the customer
- **THEN** the page says that they are not checked, and shows `@MapAll(source = "order.customer")` as the way to check them

#### Scenario: A patch
- **WHEN** a reader gets an error for a property of a patch at the level `IGNORE`
- **THEN** the page says that the object that is laid over a second one is checked at each level, and that a replaced value is not reported

#### Scenario: The limits
- **WHEN** a reader reads the page
- **THEN** it says that a method that gets a complete object hides new fields, that a calculated value is never asked for, and that a field with a different name than its accessor, as in a Protobuf message, is not found

#### Scenario: The errors for a wrong name
- **WHEN** a reader gets an error for an `@Ignore`
- **THEN** the page gives the reason for each case, and says that the level has no effect on it
