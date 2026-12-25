# Spec Delta

## ADDED Requirements

### Requirement: A strategy spec asserts the rule and not the code

The unit spec of a built-in strategy SHALL assert the label, the weight, the premises, the used options and the requested members of each rule, or the text of the refusal. It SHALL NOT assert generated source text. It SHALL contain a goal that the strategy does not answer, and SHALL separate this case from a refusal.

#### Scenario: A rule for each element
- **WHEN** a spec asks a container strategy for `List<A>` to `List<B>`
- **THEN** it asserts a premise for each element from `A` to `B`

#### Scenario: A goal of a different strategy
- **WHEN** a spec asks a strategy that can refuse for a goal outside its task
- **THEN** it asserts an empty answer and not a refusal

## REMOVED Requirements

### Requirement: Assertion scope is OperationSpec metadata only
**Reason**: A strategy answers with rules.
**Migration**: See "A strategy spec asserts the rule and not the code".

### Requirement: Container strategies assert their child-scope declaration
**Reason**: There are no child scopes.
**Migration**: See "A strategy spec asserts the rule and not the code".
