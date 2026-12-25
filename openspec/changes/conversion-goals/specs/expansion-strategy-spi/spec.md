# Spec Delta

## ADDED Requirements

### Requirement: A strategy answers for one goal

`ExpansionStrategy` SHALL have two questions: which rules solve a goal, and which values one segment of a source path gives. Both SHALL be empty by default. A strategy SHALL decide only from its question and the type seam. It SHALL NOT see other goals, other strategies or the graph.

#### Scenario: A conversion
- **WHEN** a strategy converts a `String` to a `UUID`
- **THEN** it answers a goal with the target `UUID` and names `String` as the type that it needs

#### Scenario: An element type
- **WHEN** a strategy maps the elements of its own container type
- **THEN** it reads the element type from the source of the goal and writes no type variable

### Requirement: A rule states what it needs

A rule SHALL have a label, a weight, its code and its premises. A premise SHALL be one of: the same source as a different type, the source as it is, a function for each element, a function for a present value, an ambient value, or a declared child of the target. A rule SHALL be able to state that it can throw for a valid value.

#### Scenario: A function for each element
- **WHEN** a rule needs a function from `A` to `B` for each element
- **THEN** its code gets a complete lambda or the body for one element

#### Scenario: A rule that can throw
- **WHEN** one rule can throw and a different rule of the goal cannot
- **THEN** the rule that cannot throw is selected, also with a higher weight

### Requirement: A strategy reads one step of a source path

The answer for a segment SHALL contain the type of the value, its nullness, a weight and the code for the access. A strategy SHALL also be able to refuse a segment with a message.

#### Scenario: An own accessor
- **WHEN** a strategy reads the segment `x` of a `Node` with `node.get("x")`
- **THEN** a path through a `Node` works at each depth, also after a nullable step

### Requirement: The strategy is a part of the identity of a rule

Two rules of different strategies SHALL be different, also with the same label, types and weight. An error about a strategy SHALL name its class.

#### Scenario: Two strategies for one container
- **WHEN** a third-party strategy collects a `List` with the same label and weight as the built-in one
- **THEN** the compilation fails with an ambiguity that names both classes, independent of their names

### Requirement: A weight is not negative

A rule or a step with a negative weight SHALL be a compile error that names the strategy.

#### Scenario: A negative weight
- **WHEN** a strategy offers a rule with the weight `-1`
- **THEN** the compilation fails, and the error names the class of the strategy

### Requirement: A rule states the options that it used

A rule SHALL state each option of the binding that has an effect on its code. An option that no rule of the plan states SHALL be reported as unused.

#### Scenario: A format
- **WHEN** a rule for a `String` reads the option `format`
- **THEN** the rule states it, and the option is not reported

### Requirement: A rule can request a member of the generated class

A rule SHALL be able to request a constant, a field or a helper method. Equal requests of one mapper SHALL give one member. The engine SHALL select a free name and give a reference to the code of the rule.

#### Scenario: Two equal formatters
- **WHEN** two properties need the same formatter
- **THEN** the generated class contains one constant for it

## REMOVED Requirements

### Requirement: ExpansionStrategy has two questions and no priority
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A strategy answers for one goal" and "A strategy reads one step of a source path".

### Requirement: A strategy can ask for one argument
**Reason**: The strategy interface has new questions and answers.
**Migration**: The engine creates the goal for a default. A strategy uses the premise for the same source.

### Requirement: Directive type
**Reason**: The strategy interface has new questions and answers.
**Migration**: A goal gives the options of its binding.

### Requirement: OperationSpec carries consumed option keys
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A rule states the options that it used".

### Requirement: OperationSpec may request a deduplicated class member
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A rule can request a member of the generated class".

### Requirement: OperationSpec result type
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A rule states what it needs".

### Requirement: Demand decision context
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A strategy answers for one goal".

### Requirement: The produce demand shows its one declared source
**Reason**: The strategy interface has new questions and answers.
**Migration**: The source is a part of the goal.

### Requirement: TypeProbe and Containers forward to the ResolveCtx seam
**Reason**: The strategy interface has new questions and answers.
**Migration**: Use the methods of `ResolveCtx`.

### Requirement: Two strategy questions, both candidate-free and myopic
**Reason**: The strategy interface has new questions and answers.
**Migration**: See "A strategy answers for one goal".

### Requirement: Port declares an explicit sourcing mode
**Reason**: The strategy interface has new questions and answers.
**Migration**: The kind of a premise states it.
