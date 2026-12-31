# Spec Delta

## MODIFIED Requirements

### Requirement: A strategy reads one step of a source path

The answer for a segment SHALL contain the type of the value, its nullness, a weight and the code for the access. It SHALL also contain the member that the code reads, or state that it reads none. An accessor SHALL describe only the read of a present object. For an object that can be absent, percolate SHALL read the segment only if the object is present, and the value SHALL be nullable (see `source-path-resolution`).

#### Scenario: An own accessor
- **WHEN** a strategy reads the segment `x` of a `Node` with `node.get("x")`
- **THEN** a path through a `Node` works at each depth, also after a nullable step, and the strategy contains no code for an absent `Node`

#### Scenario: A read of a member
- **WHEN** an accessor gives a read for the method `fetchName()` and states no other result
- **THEN** the result is the type of the method for this parent, and an error about the read stands at the method

#### Scenario: A forgotten member
- **WHEN** an author writes a read and names neither a member nor that it has none
- **THEN** the code of the accessor does not compile
