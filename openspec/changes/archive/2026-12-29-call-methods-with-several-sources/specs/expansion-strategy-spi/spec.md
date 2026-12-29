# Spec Delta

## ADDED Requirements

### Requirement: A goal says that its arguments are named

A goal with a named method SHALL say if the method gets the parameters of the mapper method by name, because the author declared no source. The answer SHALL be no by default.

#### Scenario: No source
- **WHEN** the author declares `using` without a `source`
- **THEN** the goal has the name of the method and no source, and says that the arguments are named

#### Scenario: A source with a default
- **WHEN** the author declares `using`, a `source` and a `defaultValue`
- **THEN** the goal does not say that the arguments are named

## MODIFIED Requirements

### Requirement: A rule states what it needs

A rule SHALL have a label, a weight, its code and its premises. A premise SHALL be one of: the same source as a different type, the source as it is, a function for each element, a function for a present value, an ambient value, a parameter of the mapper method by its name, a declared child of the target, the source as one of its subtypes, or the declared target for a source without a branch. A rule SHALL be able to state that it can throw for a valid value.

#### Scenario: A function for each element
- **WHEN** a rule needs a function from `A` to `B` for each element
- **THEN** its code gets a complete lambda or the body for one element

#### Scenario: A rule that can throw
- **WHEN** one rule can throw and a different rule of the goal cannot
- **THEN** the rule that cannot throw is selected, also with a higher weight

#### Scenario: A premise for a source without a branch
- **WHEN** a rule needs the declared target for a source without a branch, and the author declared none
- **THEN** the rule is refused with the reason that the strategy gives

#### Scenario: A parameter by its name
- **WHEN** a rule needs the parameter `settings` as a type `S`, and the mapper method has `settings` with a different type
- **THEN** percolate converts the parameter, and the strategy does not see the parameters of the mapper method
