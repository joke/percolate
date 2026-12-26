# Spec Delta

## ADDED Requirements

### Requirement: Generation does not change a plan

`GenerateStage` (and any phase it invokes) SHALL NOT change a goal, a rule or a plan. It SHALL read the method plans that the earlier stages made. Thus the `.dot` debug output shows the plans that `GenerateStage` consumed.

#### Scenario: Generation changes no plan
- **WHEN** `GenerateStage` has run for a mapper
- **THEN** its plans are the same as they were before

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
strategies (a strategy still receives its operand `CodeBlock`s through `IncomingValues` and cannot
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
- **WHEN** the `OperationCodegen.render(IncomingValues)` of an n-ary rule is invoked for a hoisted argument
- **THEN** the `IncomingValues` operand it reads is a variable-reference `CodeBlock`, and the strategy makes no distinction from an inline-expression operand

#### Scenario: A bare parameter argument is not aliased
- **WHEN** a two-arg rule `new Pair(Person, Person)` is fed directly by the parameters `person` and `person2`
- **THEN** the body renders `return new Pair(person, person2);` with no `Person v = person;` aliasing statements

### Requirement: A value with several users is materialised once

The generate stage SHALL render a value consumed by more than one premise of the plan exactly once — as a
single local variable referenced at each use site — rather than re-rendering (and so re-evaluating)
its producing expression per use. A shared value SHALL be hoisted by virtue of being shared, even
when it would otherwise render inline. The generator SHALL NOT rely on accessor idempotency to excuse
duplicate evaluation.

#### Scenario: A value feeding two premises is emitted once
- **WHEN** one value `name:String` feeds premises of two rules of the plan
- **THEN** the generated code declares one local for it and references that local at both use sites, evaluating the producing expression exactly once

### Requirement: Method bodies render by walking the plan

`BuildMethodBodies` SHALL compose each method body from the plan of the method (`plan-extraction`), from the goal of
its return value: it SHALL render the selected rule of the goal by invoking its codegen with `IncomingValues` keyed by
**premise name**, where each incoming value is the recursively materialised value of that premise — a **variable
reference** when it is hoisted to a local (see "Assembly arguments are hoisted to local variables"), otherwise its
inline expression. A **direct container-return** method SHALL render exactly like any other: the selected rule of the
return value is the `collect`/`wrap` rule, and the per-element transform is the content of a lambda. The generator
SHALL NOT infer wiring from shared codegen instances or labels, and SHALL NOT read `Nullability` to decide wiring.

#### Scenario: Fan-in renders from the chosen producer
- **WHEN** the selected rule of the root is `new Address(int,String)` with premises `number`,
  `street`
- **THEN** the body renders the codegen of that rule once, with incoming values keyed `number` and
  `street`

#### Scenario: No group or label reads
- **WHEN** the source of `BuildMethodBodies` is inspected
- **THEN** it references no grouping label, no group id, and no edge-carried consumer slot

#### Scenario: A direct container-return body renders from the return value
- **WHEN** `List<DAO> mapAddresses(Set<DTO>)` has a plan whose rule for the return value is `collect` over a `map` delegating to `mapAddress`
- **THEN** the body renders `return src.stream().map(e -> mapAddress(e)).collect(...)`, ignoring each rule that was not selected

When the selected rule of the return value carries a **`BodyCodegen`** rather than an
`OperationCodegen`, `BuildMethodBodies` SHALL render the **complete body of that rule verbatim** as the
method body — it SHALL NOT wrap the output in `return <expr>;`. All expression-shaped
(`OperationCodegen`) rules continue to render as `return <expr>;`. The generator SHALL dispatch
**solely** on which codegen shape the rule supplied and SHALL make no code-generation choice of its
own — it SHALL read no target Java version and no processor option to decide the body form.

#### Scenario: A return-root BodyCodegen renders verbatim
- **WHEN** the selected rule of the return value carries a `BodyCodegen` (e.g. an enum conversion emitting a
  `switch` body)
- **THEN** `BuildMethodBodies` emits the rendered body of that rule verbatim as the method body, with no
  enclosing `return <expr>;`
- **AND** the generator branches only on the codegen shape, reading no target Java version and no
  processor option

### Requirement: A scoped premise renders as a lambda body

A rule with a scoped premise (`each` or `present`) SHALL render the plan of this premise as the body of a lambda.
Each such use SHALL render its own lambda, with its own names. The lambda **parameter name** SHALL come from the type of
the variable of the premise, **independent of whether the body uses the variable**; it SHALL fall back to `element`
when the type has no name, and SHALL be unique within the method body. The result of the body is the result of the
lambda, and the codegen of the rule weaves the container call (`map`, `flatMap`) around it.

#### Scenario: Stream element mapping renders a lambda
- **WHEN** the plan contains a `map` rule for `Stream<A> → Stream<B>`
- **THEN** the generated body contains the stream call with a lambda whose body is the rendered plan of the element

#### Scenario: An unused element still binds its lambda parameter
- **WHEN** the plan of an element does not reference the element
- **THEN** the generated lambda still declares its parameter (e.g. `stream.map(element -> <constant>)`)

#### Scenario: One goal in two lambdas
- **WHEN** two chosen rules map elements to the same goal
- **THEN** the generated body contains two lambdas, and no two variables have the same name

### Requirement: Nullness handling renders as ordinary rules

Code generation SHALL contain no nullability weaving: `[coalesce]` and the null-safe mapping
are rules of the plan, rendered through the same codegen contract as any other Operation. The generated
output for a `NULLABLE → NON_NULL` crossing is the coalescing form of a declared default.

#### Scenario: Crossing renders via its rule
- **WHEN** a nullable source feeds a non-null premise and the binding declares a default
- **THEN** the rendered expression is produced by the codegen of the `[coalesce]` rule, not by
  generator-side wrapping

## MODIFIED Requirements

### Requirement: Stream stages render as a threaded pipeline

Each plain container rule in the plan (`iterate`, `collect`, `wrap`, `unwrap`) SHALL render by
threading its single container snippet onto the rendered expression of its operand, so a chain of such
rules composes into one fluent pipeline expression. The generator SHALL NOT fuse
`iterate`/`map`/`collect` into the codegen of one rule.

The threaded pipeline expression SHALL carry a soft wrap point (JavaPoet `$Z`, a zero-width space)
immediately before each chained call's leading `.`, so that once the fully-threaded expression exceeds
JavaPoet's column limit it wraps at a call boundary onto a continuation line, rather than rendering as
one unbroken line. Below the column limit the wrap point SHALL have no visible effect — the rendered
text SHALL be identical to today's unwrapped form. This is a purely textual property of each
rule's own codegen snippet; the composer (`BuildMethodBodies`) SHALL NOT itself insert, remove, or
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

### Requirement: GenerateStage pipeline stage

The processor SHALL ship a `GenerateStage` class in package `io.github.joke.percolate.processor.stages.generate` implementing `Stage`. It SHALL be `@Inject`-constructed by Dagger via `@RequiredArgsConstructor(onConstructor_ = @Inject)` and provided through `ProcessorModule`'s ordered `List<Stage>` provision such that it runs as the *last* stage in `Pipeline.process(typeElement)`.

`GenerateStage.run(MapperContext)` SHALL be a read-only consumer of the method plans (`plan-extraction`) produced by earlier stages. It SHALL NOT mutate the goals or any field on `MapperContext` other than (optionally) generate-stage-local state.

Internally `GenerateStage` SHALL orchestrate two phases:
1. `BuildMethodBodies` — walks the extracted plan per abstract method and produces a `List<MethodImpl>`.
2. `AssembleMapperType` — assembles the `List<MethodImpl>` into a `JavaFile` and writes it via the injected `Filer`.

The split between the two phases SHALL be internal to `GenerateStage`. The intermediate `List<MethodImpl>` SHALL NOT be added to `MapperContext`'s public surface; it lives in stage-local scope.

#### Scenario: GenerateStage runs last in the pipeline

- **WHEN** the `ProcessorModule`-provided ordered `List<Stage>` is inspected
- **THEN** the last element is an instance of `GenerateStage`

#### Scenario: GenerateStage does not mutate the graph

- **WHEN** `GenerateStage.run(ctx)` returns
- **THEN** the plans of `ctx` are the same as they were on entry
- **AND** no graph-append method (`apply(AddValue)`, `apply(AddOperation)`, `valueFor`) has been invoked during the stage

#### Scenario: GenerateStage composes the two phases internally

- **WHEN** the source of `GenerateStage` is inspected
- **THEN** it invokes `BuildMethodBodies` and `AssembleMapperType` in that order against the same `MapperContext`
- **AND** no other path constructs `JavaFile` instances outside `AssembleMapperType`

### Requirement: Strategy-requested class members are hoisted and deduplicated

When operations in the extracted plan declare member requests (see the `expansion-strategy-spi` capability), `GenerateStage` SHALL collect them during the same recursive plan walk that gathers hoisted locals, **deduplicate** them by their content dedup key across all method bodies of the generated type, allocate a unique class-scope name per distinct member (via a class-scoped `NameAllocator`, the sibling of the method-scoped local allocator), and emit each distinct member once on the generated type.

A **field** request SHALL emit a field with the requested type and initializer. A **method** request SHALL emit a method with the requested return type, the requested parameters in the requested order, and the requested body. Both kinds SHALL share one dedup namespace and one name allocator. The modifiers of every emitted member SHALL follow the configurable member style (see *Generated member modifiers are configurable*).

Each requesting rule's codegen SHALL reference the member by its allocated name through the same indirection used for a hoisted local, so the composer holds zero field syntax and zero method syntax. Member collection SHALL mutate neither the goals nor the plan.

#### Scenario: Two methods sharing a formatter emit one field

- **WHEN** two mapper methods both parse with `@Map(format = "yyyy-MM-dd")` into `java.time` targets
- **THEN** the generated type declares exactly one `DateTimeFormatter` field initialized with `DateTimeFormatter.ofPattern("yyyy-MM-dd")`
- **AND** both method bodies reference that single field

#### Scenario: Distinct patterns emit distinct fields

- **WHEN** one method uses `@Map(format = "yyyy-MM-dd")` and another uses `@Map(format = "dd.MM.yyyy")`, both into `java.time` targets
- **THEN** the generated type declares two distinct `DateTimeFormatter` fields with distinct names

#### Scenario: An inline production requests no field

- **WHEN** a mapper method formats a `java.util.Date` with a per-call `SimpleDateFormat`
- **THEN** the generated type declares no `SimpleDateFormat` field and the method body constructs it inline

#### Scenario: A method request emits a method

- **WHEN** an operation in the extracted plan declares a method member request
- **THEN** the generated type declares one method with the requested return type, parameters and body
- **AND** the requesting operation's rendered expression calls it by its allocated name

#### Scenario: Two methods sharing a helper emit one method

- **WHEN** two mapper methods both assemble the same target from the same declared children
- **THEN** the generated type declares exactly one helper method
- **AND** both method bodies call it

### Requirement: Hoisted locals are named after their slot

A hoisted local SHALL be named after the slot its value materialises — the target member
or the last source path segment —
rather than an opaque counter (`v0`, `v1`). A
container lambda parameter SHALL be named after its element type. When the value has no name, the local
SHALL fall back to a stable default (`value`); when the element type is unavailable the lambda
parameter SHALL fall back to `element`.

Names SHALL be made unique within the method body so that no local shadows a method parameter, no two
declarations collide, and reserved words are sanitised — colliding names get a numeric suffix. The
method's parameter names SHALL be reserved before any local is named.

#### Scenario: A constructor argument is named after its target field
- **WHEN** the argument values of `new Thing(String status, int count)` are hoisted
- **THEN** the locals are `String status = ...;` and `int count = ...;`, not `v0` / `v1`

#### Scenario: A shared source value is named after its source segment
- **WHEN** the source value `person.name` is shared by two target members and hoisted once
- **THEN** the local is `String name = person.getName();` (the last path segment), referenced at both sites

#### Scenario: A name that would shadow a parameter is uniquified
- **WHEN** a slot name equals a method parameter name already in scope
- **THEN** the local is given a suffixed unique name so it does not shadow the parameter

### Requirement: Local declaration style is configurable

The generate stage SHALL render hoisted local declarations according to two independent compile-time
processor options, both defaulting to off, and both advertised by `getSupportedOptions()`:

- `percolate.locals.final` — when `true`, each hoisted local is declared `final`.
- `percolate.locals.var` — when `true`, each hoisted local is declared with `var` in place of its
  explicit type.

The two options SHALL compose (`final var <name> = <expr>;`). Neither option SHALL change *which*
values hoist, the declaration order, or the chosen names — only the declaration syntax. The style
SHALL be invisible to strategies (a strategy still receives operand `CodeBlock`s through
`IncomingValues` and cannot observe the declaration syntax of any local).

#### Scenario: Default style is an explicit-type, non-final declaration
- **WHEN** neither option is set
- **THEN** a hoisted local renders as `String first = person.getFirst();`

#### Scenario: percolate.locals.final prefixes final
- **WHEN** `percolate.locals.final=true`
- **THEN** a hoisted local renders as `final String first = person.getFirst();`

#### Scenario: percolate.locals.var uses var
- **WHEN** `percolate.locals.var=true`
- **THEN** a hoisted local renders as `var first = person.getFirst();`

#### Scenario: Both options compose
- **WHEN** both `percolate.locals.final=true` and `percolate.locals.var=true`
- **THEN** a hoisted local renders as `final var first = person.getFirst();`

### Requirement: Any chain-continuation codegen rendering carries a wrap point

Every first-party `OperationCodegen`/`ScopeCodegen` rendering SHALL carry a `$Z` immediately before the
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

## REMOVED Requirements

### Requirement: Read-only graph invariant
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "Generation does not change a plan".

### Requirement: Assembly arguments hoist to local variables
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "Assembly arguments are hoisted to local variables".

### Requirement: A shared Value is materialised once
**Reason**: It names types of the old engine or the old SPI.
**Migration**: See "A value with several users is materialised once".

### Requirement: Method bodies render by walking the extracted plan
**Reason**: Replaced by "Method bodies render by walking the plan", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: Child scopes render as lambda bodies
**Reason**: Replaced by "A scoped premise renders as a lambda body", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.

### Requirement: Nullness handling renders as ordinary Operations
**Reason**: Replaced by "Nullness handling renders as ordinary rules", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.
