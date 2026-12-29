# Spec Delta

## ADDED Requirements

### Requirement: A method body renders by walking the plan

`BuildMethodBodies` SHALL compose each method body from the plan of the method (`plan-extraction`), from the goal of
its return value: it SHALL render the selected rule of the goal by invoking its code with a `CodeContext` that gives each value by its
**premise name**, where each value is the recursively materialised value of that premise — a **variable
reference** when it is hoisted to a local (see "Assembly arguments are hoisted to local variables"), otherwise its
inline expression. A **direct container-return** method SHALL render exactly like any other: the selected rule of the
return value is the `collect`/`wrap` rule, and the per-element transform is the content of a lambda. The generator
SHALL NOT infer wiring from shared codegen instances or labels, and SHALL NOT read `Nullability` to decide wiring.

#### Scenario: Fan-in renders from the chosen producer
- **WHEN** the selected rule of the root is `new Address(int,String)` with premises `number`,
  `street`
- **THEN** the body renders the codegen of that rule once, with the values `number` and
  `street`

#### Scenario: No group or label reads
- **WHEN** the source of `BuildMethodBodies` is inspected
- **THEN** it references no grouping label, no group id, and no edge-carried consumer slot

#### Scenario: A direct container-return body renders from the return value
- **WHEN** `List<DAO> mapAddresses(Set<DTO>)` has a plan whose rule for the return value is `collect` over a `map` delegating to `mapAddress`
- **THEN** the body renders `return src.stream().map(e -> mapAddress(e)).collect(...)`, ignoring each rule that was not selected

When the selected rule of the return value has code in the form of **statements** rather than an
expression, `BuildMethodBodies` SHALL render the **complete body of that rule verbatim** as the
method body — it SHALL NOT wrap the output in `return <expr>;`. All rules with an
expression continue to render as `return <expr>;`. The generator SHALL dispatch
**solely** on the form that the code states (see `generated-code-contract`) and SHALL make no code-generation choice of its
own — it SHALL read no target Java version and no processor option to decide the body form.

#### Scenario: Statements for the return value render verbatim
- **WHEN** the selected rule of the return value has code in the form of statements (e.g. an enum conversion emitting a
  `switch` body)
- **THEN** `BuildMethodBodies` emits the rendered body of that rule verbatim as the method body, with no
  enclosing `return <expr>;`
- **AND** the generator branches only on the form, reading no target Java version and no
  processor option

## MODIFIED Requirements

### Requirement: Any chain-continuation codegen rendering carries a wrap point

Every first-party `Codegen` SHALL carry a `$Z` immediately before the
leading `.` of any call it chains onto a rendered operand (its format string appends `.methodName(...)`
after the spliced-in operand) — not only container/stream pipelines, but any capability's strategy.
This covers, without limitation: the nullness `[coalesce]` crossing's `Optional.orElse(D)` form, the
accessor path resolvers (`GetterPathResolver`, `MethodPathResolver`, `FieldPathResolver`),
`MethodCallBridge`'s method-call rendering, `PrimitiveWrapperConversion`'s unbox accessor, and the
`reactor`/`reactor-blocking` scalar bridges (`CollectList`, `FluxSingle`, `SingleOptional`, and the
blocking crossings). A rendering that prepends rather than chains (a cast `"($T) $L"`, a bare `"this"`,
a `wrap`-style `"$T.of($L)"`) has no leading `.` to mark and is unaffected. This requirement governs
rendered-text composition uniformly; it does not change any of those other capabilities' matching,
weighting, or premise semantics.

#### Scenario: A nullness coalesce crossing carries a wrap point
- **WHEN** the `[coalesce]` rule's `Optional<T> → T` form is rendered
- **THEN** its `orElse(...)` call's leading `.` carries a `$Z`, so a long coalesce expression composed
  with other operand expressions wraps at that boundary rather than overflowing one line

#### Scenario: An accessor path segment carries a wrap point
- **WHEN** `GetterPathResolver`, `MethodPathResolver`, or `FieldPathResolver` renders its accessor call
  or field reference onto the parent operand
- **THEN** the leading `.` of that accessor carries a `$Z`, so a long source-path descent composed of
  several accessor segments wraps at a segment boundary rather than overflowing one line

### Requirement: Assembly arguments are hoisted to local variables

The generate stage SHALL materialise a value of the plan as a local variable declaration
(`<Type> <name> = <expr>;`), emitted before the statement that uses it and referenced by `<name>`
at each use site, **iff** that value feeds a premise of an **n-ary** rule
(a rule with two or more premises) — that is, the arguments of multi-argument constructor / assembly
calls become named locals. A value whose only consumers are single-premise rules (container
`iterate` / `collect` / `flatMap` / `wrap` / `unwrap`, conversions, accessors, nullness crossings)
SHALL remain inline, so a fluent container pipeline still renders as one threaded chain (consistent
with "Stream stages render as a threaded pipeline").

A value with **no rule** — a bare parameter or an element-lambda variable, which
already renders as a simple name — SHALL NOT be hoisted, even when it feeds an n-ary rule; aliasing it
into `Person v = person;` would add only noise.

The method's root value SHALL render inline as the `return` expression — never as a trailing
temporary (`return new Human(street, first);`, not `Human v = ...; return v;`).

Local declarations within a scope SHALL be emitted in dependency (topological) order, so every
variable is declared before its first reference; the plan is acyclic, so a post-order walk of the
values of the plan yields such an order.

The hoist decision and variable naming SHALL be a **pure function of the plan**, implemented
as a separable helper within the generate stage. It SHALL NOT mutate the plan, SHALL NOT add a codegen intermediate representation, and SHALL be invisible to
strategies (the code of a strategy gets its values from the `CodeContext` and cannot
observe whether an operand is an inline expression or a variable reference).

#### Scenario: Constructor arguments become locals
- **WHEN** the selected rule of `mapAddress`'s root is `new Human.Address(int number, String street)` (two premises)
- **THEN** the body declares a slot-named local for each argument (`int number = address.getNumber();` and `String street = address.getStreet();`) before `return new Human.Address(number, street);`

#### Scenario: Single-input chains stay inline
- **WHEN** the plan for a target is a container pipeline `wrap ⟵ collect ⟵ map ⟵ flatMap ⟵ iterate`, every stage with one input
- **THEN** the pipeline renders as one fluent chain with no intermediate locals between the stages
- **AND** only the chain's overall result is hoisted, and only when it feeds an n-ary assembly premise

#### Scenario: Return-root renders inline
- **WHEN** the selected rule of the return value is an n-ary constructor
- **THEN** the body's final statement is `return new <Type>(<arg references>);`, with no `<Type> v = ...; return v;` temporary

#### Scenario: Hoisting is invisible to strategies
- **WHEN** the code of an n-ary rule asks for a hoisted argument
- **THEN** the value that it gets is a variable-reference `CodeBlock`, and the strategy makes no distinction from an inline-expression operand

#### Scenario: A bare parameter argument is not aliased
- **WHEN** a two-arg rule `new Pair(Person, Person)` is fed directly by the parameters `person` and `person2`
- **THEN** the body renders `return new Pair(person, person2);` with no `Person v = person;` aliasing statements

## REMOVED Requirements

### Requirement: Method bodies render by walking the plan

**Reason**: It names the removed interfaces, also in the name of a scenario.

**Migration**: See "A method body renders by walking the plan". The behaviour is the same.

### Requirement: IncomingValues runtime implementation

**Reason**: It describes a class of the processor. The behaviour is now a contract with the author of an extension.

**Migration**: See "The code of a step reads each premise by its name" in `generated-code-contract`.
