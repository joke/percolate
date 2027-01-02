# Spec Delta

## MODIFIED Requirements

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
- **THEN** the page refers to the section about Lombok, and does not ask for an order of the processors

## ADDED Requirements

### Requirement: The manual explains the use with other processors

The user manual SHALL have a section about other annotation processors. It SHALL say that percolate and Lombok work in both orders on the processor path, and that a class that a different processor generates can be used in a mapper. It SHALL name the limits.

#### Scenario: Lombok
- **WHEN** a reader uses Lombok and percolate in one module
- **THEN** the section says that no order and no additional artifact is necessary

#### Scenario: The limits of the wait for Lombok
- **WHEN** a reader has a processor that generates mappers or classes with annotations of Lombok
- **THEN** the section names the two cases in which a member of Lombok can be missing without a message, and a solution for each

#### Scenario: A different processor that changes classes
- **WHEN** a reader uses a processor other than Lombok that adds members to an existing class
- **THEN** the section says that percolate does not wait for it, what can occur, and that this processor must be before percolate on the processor path
