# Spec Delta

## ADDED Requirements

### Requirement: The manual includes a page for extension authors

The manual SHALL contain a page about extensions in the `spi` module. Its worked example SHALL be a real, compiled strategy, such as the one of the `reactor` module, with a behavioural test. The page SHALL state that a third-party annotation is supported by a reader, without a change of percolate.

#### Scenario: Extending section is reachable and uses a real strategy
- **WHEN** the navigation of the manual is read
- **THEN** it contains a page about extensions whose worked example is a real `reactor` strategy with a compiled behavioural test

#### Scenario: Third-party annotation support is documented
- **WHEN** the page is read
- **THEN** it shows that a third-party annotation is supported by a `DirectiveReader`, with no change to percolate

### Requirement: The page for authors explains each role

The page SHALL start with the selection of a role by its question. It SHALL explain each role in a part of its own, with `RuleStrategy` as the advanced role after all others. It SHALL state that one registration is enough for a class with several roles, and that an extension SHALL NOT keep a type from one question to the next.

#### Scenario: An author with a simple conversion
- **WHEN** an author reads only the part about conversions
- **THEN** the part is complete, and names no kind of rule and no premise

#### Scenario: One class with two roles
- **WHEN** the example for an own annotation is read
- **THEN** it shows the reader and the conversion as two classes, and says that one class can have both roles

### Requirement: The page for authors explains refusals and rejections

The page SHALL state how a strategy refuses a goal with a reason and does not emit a diagnostic itself. It SHALL state when a reader rejects a declaration, and when it leaves the decision to a strategy.

#### Scenario: A declaration that is wrong in itself
- **WHEN** an author wants to report two members of an annotation that exclude each other
- **THEN** the page says that the reader rejects them

#### Scenario: A goal that cannot be served
- **WHEN** an author wants to report that a text is no value of a type
- **THEN** the page says that the strategy refuses the goal

## MODIFIED Requirements

### Requirement: The manual shows a strategy for each question

The Extending section SHALL show a conversion, a construction, a container, an accessor and a text form, each with a compiled example. The migration page SHALL show the conversion, the container and the accessor before and after 2.0.0.

#### Scenario: An author migrates a conversion
- **WHEN** an author has a conversion for version 1.3
- **THEN** the migration page shows the same kind of conversion for 2.0.0

## REMOVED Requirements

### Requirement: The manual includes an Extending section for strategy authors
**Reason**: It described two roles. There is one role for each question now.
**Migration**: See "The manual includes a page for extension authors" and "The page for authors explains each role".
