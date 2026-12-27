# Spec Delta

## MODIFIED Requirements

### Requirement: The types decide the structure

For a source and a target without declared children and without declared branches for subtypes, percolate SHALL take the first of these cases that applies: the same type; a method for exactly this pair; a source that can be absent; a supertype; a method that fits; two sequences or two maps; a target container; a source sequence; two plain values. If this case has no solution, the compilation SHALL fail. Percolate SHALL NOT try a later case.

#### Scenario: The correct route is not possible
- **WHEN** a `@Nullable List<List<A>>` feeds a `List<List<C>>` that is not `@Nullable`
- **THEN** the compilation fails, and no other route gives a list with a different nesting

#### Scenario: The value for an ambient parameter is missing
- **WHEN** the method for this pair has an `@Ambient` parameter, and the mapper method does not supply it
- **THEN** the compilation fails, and the error names the parameter and the method

#### Scenario: Each place
- **WHEN** one pair of types occurs as a return value, a property and an element
- **THEN** percolate takes the same case at each place

#### Scenario: Declared branches
- **WHEN** a method declares branches for the subtypes of its source (see `subtype-mapping`)
- **THEN** the branches decide for a present value, and these cases decide in each branch

#### Scenario: Two maps
- **WHEN** a `Map<String, A>` feeds a `Map<String, C>`, and no method takes the map
- **THEN** percolate maps the entries, and it does not try a chain of conversions for the complete map
