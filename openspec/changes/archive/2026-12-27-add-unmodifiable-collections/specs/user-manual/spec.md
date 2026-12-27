# Spec Delta

## ADDED Requirements

### Requirement: The manual documents modifiable and unmodifiable collections

The page for collections SHALL say that a created collection can be changed by default. It SHALL list the names of the annotations and SHALL say that the package has no effect. It SHALL show in one table when percolate copies, wraps, or passes on, with a compiled example and its generated output.

#### Scenario: The reader wants to know the rules
- **WHEN** a reader looks for the result of each combination of a source and a target with and without a mark
- **THEN** the table gives the result, also for `@UnmodifiableView`

#### Scenario: The limits
- **WHEN** a reader looks for what the annotations do not do
- **THEN** the page says that they cause no error, that the result of a method is used as it is, that the elements can still be changed, and which types have no wrapper

#### Scenario: Hidden annotations
- **WHEN** a reader uses a compiled class with such an annotation and a JDK that hides it
- **THEN** the page says that the result can then be changed, and names the compiler argument that helps

#### Scenario: The migration
- **WHEN** a reader updates a mapper whose types already have such an annotation
- **THEN** the migration page says that the result now refuses each change
