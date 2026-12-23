# Spec Delta

## MODIFIED Requirements

### Requirement: Weight constants for path-segment access

The `percolate-spi` module's `io.github.joke.percolate.spi.Weights` class SHALL declare three `public static final int` constants encoding the relative cost of the three built-in path-segment access shapes:

```java
public static final int STEP_GETTER = STEP;   // getX() / isX()
public static final int STEP_METHOD = 2 * STEP;   // foo() — records or fluent style
public static final int STEP_FIELD  = 3 * STEP;   // direct field access
```

The numeric ordering encodes precedence: lower number means "preferred when multiple resolvers match the same `(parentType, segment)` pair." `Weights.STEP` is `1000`. If the accessors of one segment have different types, the descent SHALL continue with the output of the accessor that has the lowest weight, independent of the order in which the resolvers are asked.

#### Scenario: Weight constants declare the access-shape ordering
- **WHEN** `Weights.STEP_GETTER`, `Weights.STEP_METHOD`, and `Weights.STEP_FIELD` are inspected
- **THEN** `Weights.STEP_GETTER < Weights.STEP_METHOD < Weights.STEP_FIELD`
- **AND** all three are `public static final int`

#### Scenario: Pre-existing Weights.STEP remains for external compatibility
- **WHEN** `Weights.STEP` is referenced from any non-built-in resolver
- **THEN** the constant still resolves, and its value is `1000`

#### Scenario: A getter and a field have different types
- **WHEN** a source type has `public UUID name` and `String getName()`, and a binding reads the segment `name`
- **THEN** the generated code calls `getName()`
