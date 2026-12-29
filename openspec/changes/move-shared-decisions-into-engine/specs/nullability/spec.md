# Spec Delta

## ADDED Requirements

### Requirement: The engine explains a null contradiction

Percolate SHALL explain itself that a source can be absent and its declared target cannot, and that a type argument of the source has a different nullness. A strategy SHALL NOT need code for it. If a strategy refuses the same mapping, or handles the absent value with an option of the author, percolate SHALL NOT add this explanation.

#### Scenario: Without the built-in strategies
- **WHEN** only extensions of a third party are on the processor path, and a `@Nullable A` feeds an `A` that is not `@Nullable`
- **THEN** the error says that the source can be `null`, and names the solutions

#### Scenario: A wrong default
- **WHEN** a `@Nullable Integer` feeds an `int`, and the binding declares `defaultValue = "abc"`
- **THEN** the error names the wrong text, and does not propose a `defaultValue`
