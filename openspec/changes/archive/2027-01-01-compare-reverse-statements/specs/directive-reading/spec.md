# Spec Delta

## ADDED Requirements

### Requirement: The reverse of an option is a part of its declaration

If two supertypes declare one method, and an option or a branch has a different slot or a different statement about its reverse in the two declarations, percolate SHALL report the same error as for a different `@Map`. This SHALL NOT depend on a reverse method in the mapper. The names of the supertypes SHALL NOT have an effect.

#### Scenario: Different replacements
- **WHEN** two supertypes declare the same method with an equal option, and the reader states a different replacement for each
- **THEN** the compilation fails, and the error states that the declarations are different

#### Scenario: A statement in one declaration only
- **WHEN** two supertypes declare the same method with an equal branch, and the reader states only for one of them that it is dropped
- **THEN** the compilation fails, and the error states that the declarations are different

#### Scenario: An enum mapping in a generic supertype
- **WHEN** two supertypes declare the same method with an equal `@MapEnum`, and the source is a type variable in one of them
- **THEN** the compilation fails with the same error for each order of the names of the supertypes

#### Scenario: Equal statements
- **WHEN** two supertypes declare the same method with an equal option and an equal statement about its reverse
- **THEN** the mapper compiles, and a reverse uses this statement
