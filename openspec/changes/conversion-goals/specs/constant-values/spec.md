# Spec Delta

## MODIFIED Requirements

### Requirement: ConstantValue emits a rule without premises

`ConstantValue` SHALL emit a `Rule` without premises whose codegen renders the coerced literal and
whose result is `NON_NULL`. A rule without premises is a base case of the search (a finite
cost with nothing to feed) — the one place vacuous satisfaction is correct, because the
goal-spec gate (not reachability) protects declared bindings. Coercion scope, strictness, and failure
diagnostics are unchanged.

#### Scenario: Constant is base-case reachable
- **WHEN** a binding declares `constant = "42"` for an `int` target
- **THEN** a rule without premises that gives a `NON_NULL` `int` is reachable with no further goals

## RENAMED Requirements

- FROM: `### Requirement: ConstantValue emits a zero-port Operation`
- TO: `### Requirement: ConstantValue emits a rule without premises`
