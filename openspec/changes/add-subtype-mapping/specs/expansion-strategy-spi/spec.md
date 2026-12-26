# Spec Delta

## ADDED Requirements

### Requirement: A goal names its declared branches

A goal SHALL tell a strategy which branches the author declared for it, apart from its options. A rule SHALL state each branch that it uses. A branch that no rule of the plan states SHALL be reported as a declaration without an effect. The engine SHALL NOT read the content of a branch.

#### Scenario: A goal with a named method
- **WHEN** the return value of a method has a named method and branches
- **THEN** its goal has the branches, and has no options

#### Scenario: No strategy reads branches
- **WHEN** no strategy on the processor path answers a goal with branches
- **THEN** the compilation fails, and does not ignore the branches

### Requirement: The seam answers which subtypes a sealed type permits

`ResolveCtx` SHALL answer which subtypes a type permits. The answer SHALL be empty for a type that is not sealed, and for a compiler that does not know sealed types. The artifacts SHALL stay usable with a JDK 11.

#### Scenario: A sealed interface
- **WHEN** a strategy asks for a sealed interface that is compiled with Java 17 or later
- **THEN** it gets each permitted subtype in the order of the declaration

#### Scenario: A sealed type without a permits clause
- **WHEN** the subtypes of a sealed interface stand in the same file, and the interface has no `permits`
- **THEN** the strategy gets the same answer

#### Scenario: A JDK without sealed types
- **WHEN** the processor runs with a JDK 11
- **THEN** the answer is empty, and there is no error

### Requirement: A rule can render branches

The codegen surface SHALL have a form for a rule with branches. Its code SHALL get the source, the source level, and for each branch and for the "otherwise" the local variables and the value apart, so that it can end a body with `return` or with `yield`. The engine SHALL render the bodies, and SHALL NOT select the form.

#### Scenario: A body with a local variable
- **WHEN** a branch needs a local variable, and the code of the rule is a `switch` expression
- **THEN** the branch is a block that ends with `yield`

#### Scenario: A branch without a local variable
- **WHEN** a branch is one expression
- **THEN** the code of the rule can use it without a block

## MODIFIED Requirements

### Requirement: A rule states what it needs

A rule SHALL have a label, a weight, its code and its premises. A premise SHALL be one of: the same source as a different type, the source as it is, a function for each element, a function for a present value, an ambient value, a declared child of the target, the source as one of its subtypes, or the declared target for a source without a branch. A rule SHALL be able to state that it can throw for a valid value.

#### Scenario: A function for each element
- **WHEN** a rule needs a function from `A` to `B` for each element
- **THEN** its code gets a complete lambda or the body for one element

#### Scenario: A rule that can throw
- **WHEN** one rule can throw and a different rule of the goal cannot
- **THEN** the rule that cannot throw is selected, also with a higher weight

#### Scenario: A premise for a source without a branch
- **WHEN** a rule needs the declared target for a source without a branch, and the author declared none
- **THEN** the rule is refused with the reason that the strategy gives

### Requirement: A rule states its kind

A rule SHALL state what it does with the value: use, copy, call, map a present value, map each element, wrap, convert, build, or select by the subtype. The engine SHALL order the kinds. A strategy SHALL NOT be able to change this order with a weight.

#### Scenario: A cheap rule of a later case
- **WHEN** a strategy offers to wrap a sequence with the weight 0, and the sequence can be mapped by element
- **THEN** the elements are mapped
