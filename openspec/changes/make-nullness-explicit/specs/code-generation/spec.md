# Spec Delta

## ADDED Requirements

### Requirement: A source expression is evaluated once in a null-safe mapping

The generated code of a null-safe mapping SHALL evaluate the source expression exactly one time.

#### Scenario: A getter is called once
- **WHEN** a nullable getter value passes through a conversion to a nullable target
- **THEN** the generated code contains one call of that getter for this binding

### Requirement: Names of null-safe lambdas do not collide

The parameter of each lambda of a null-safe mapping or a null-safe access SHALL have a name that no parameter of the method, no local variable and no enclosing lambda uses.

#### Scenario: Two nullable steps in a list element
- **WHEN** the path of a binding inside an element mapping has two nullable steps
- **THEN** each lambda parameter has its own name, and the generated code compiles

### Requirement: A complete method body renders inside a null-safe mapping

A production that renders a complete method body SHALL also be usable as the content of a null-safe mapping of a mapper method.

#### Scenario: A nullable enum method
- **WHEN** a mapper declares `@Nullable TargetEnum map(@Nullable SourceEnum e)`
- **THEN** the generated method returns `null` for `null`, converts each constant, and compiles for each switch style

## MODIFIED Requirements

### Requirement: Nullness handling renders as ordinary Operations

Code generation SHALL contain no nullability weaving: `[coalesce]` and the null-safe mapping
are plan Operations rendered through the same codegen contract as any other Operation. The generated
output for a `NULLABLE → NON_NULL` crossing is the coalescing form of a declared default.

#### Scenario: Crossing renders via its Operation
- **WHEN** a nullable source feeds a non-null port and the binding declares a default
- **THEN** the rendered expression is produced by the `[coalesce]` Operation's codegen, not by
  generator-side wrapping
