# Spec Delta

## ADDED Requirements

### Requirement: The argument of a named method decides about recursion

For a call with a sub-target port, the self-call rule SHALL use the declared source of that argument, not the source of the target. An argument with an accessor in its source path SHALL be a part of the parameter. An argument that is the whole parameter SHALL be refused for a self-call.

#### Scenario: A named self-call on a part
- **WHEN** a binding with the source `n.next` names the enclosing method in `using`
- **THEN** the self-call lands

#### Scenario: A named self-call on the whole parameter
- **WHEN** a binding with the source `n` names the enclosing method in `using`, and the types fit
- **THEN** the compilation fails with the message about an endless call
