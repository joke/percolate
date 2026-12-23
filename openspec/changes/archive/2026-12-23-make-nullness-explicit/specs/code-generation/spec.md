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

### Requirement: Stream stages render as a threaded pipeline

Each plain container Operation in the plan (`iterate`, `collect`, `wrap`, `unwrap`) SHALL render by
threading its single container snippet onto the rendered expression of its operand, so a chain of such
Operations composes into one fluent pipeline expression. The generator SHALL NOT fuse
`iterate`/`map`/`collect` into a single Operation's codegen.

The threaded pipeline expression SHALL carry a soft wrap point (JavaPoet `$Z`, a zero-width space)
immediately before each chained call's leading `.`, so that once the fully-threaded expression exceeds
JavaPoet's column limit it wraps at a call boundary onto a continuation line, rather than rendering as
one unbroken line. Below the column limit the wrap point SHALL have no visible effect — the rendered
text SHALL be identical to today's unwrapped form. This is a purely textual property of each
Operation's own codegen snippet; the composer (`BuildMethodBodies`) SHALL NOT itself insert, remove, or
otherwise manage wrap points — it continues to only thread operand expressions together.

#### Scenario: Cross-kind pipeline threads stage by stage
- **WHEN** the plan for `List<List<A>> → Optional<Set<B>>` is
  `wrap ⟵ collect ⟵ flatMap ⟵ iterate`
- **THEN** the rendered expression is a single chain
  `Optional.ofNullable(src.stream().flatMap(…).collect(…))`, each stage's snippet threaded onto
  its operand

#### Scenario: A short pipeline renders unwrapped
- **WHEN** the fully-threaded pipeline expression for a method body fits within JavaPoet's column limit
- **THEN** the generated source renders it on one line, identical to its pre-wrap-point rendering (no
  stray whitespace introduced by the wrap point)

#### Scenario: A long pipeline wraps at a call boundary
- **WHEN** the fully-threaded pipeline expression for a method body would exceed JavaPoet's column limit
  on one line
- **THEN** the generated source breaks the line immediately before a chained call's `.`, continuing on
  an indented line, rather than emitting one line longer than the column limit

### Requirement: Nullness handling renders as ordinary Operations

Code generation SHALL contain no nullability weaving: `[coalesce]` and the null-safe mapping
are plan Operations rendered through the same codegen contract as any other Operation. The generated
output for a `NULLABLE → NON_NULL` crossing is the coalescing form of a declared default.

#### Scenario: Crossing renders via its Operation
- **WHEN** a nullable source feeds a non-null port and the binding declares a default
- **THEN** the rendered expression is produced by the `[coalesce]` Operation's codegen, not by
  generator-side wrapping
