# Spec Delta

## ADDED Requirements

### Requirement: The manual shows what a read states

The page for authors SHALL say that a `Read` states its member, what percolate uses it for, and when a read without a member is correct. The migration page SHALL show a `Read` before and after, and SHALL name a method such as `String isOpen()` as a case that can give a new message. The page about unmapped properties SHALL describe data without a naming convention.

#### Scenario: An author writes an accessor
- **WHEN** an author reads the compiled example of an accessor
- **THEN** the example states the method that it reads, and the text says that the check for unread properties uses it

#### Scenario: An accessor with a key
- **WHEN** an author reads each segment with `node.get("x")`
- **THEN** the page names the form of a read without a member

#### Scenario: A new message
- **WHEN** a mapper with the level `ERROR` reads `person.isOpen`, and percolate reports `person.open`
- **THEN** the migration page gives the reason and shows the solutions
