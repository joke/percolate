# Spec Delta

## ADDED Requirements

### Requirement: The parameters of a candidate have the types of its own container

If two types inherit one method from a generic base type with different type arguments, the parameters of each candidate SHALL have the types that result from the type arguments of its own container. The order of the types in `uses` SHALL NOT change this.

#### Scenario: Two used types with a generic base type
- **WHEN** `First extends Base<Integer, Box>` and `Second extends Base<Long, Bag>` inherit `T conv(S source)`, a mapper uses both, and an `Integer` feeds a `Box` and a `Long` feeds a `Bag`
- **THEN** the generated code calls `conv` of `First` with the `Integer` and `conv` of `Second` with the `Long`, for both orders in `uses`
