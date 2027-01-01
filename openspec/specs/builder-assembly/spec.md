# Builder Assembly Spec

## Purpose

This spec defines how percolate assembles a target through a **builder** rather than a constructor: the
rule a builder strategy gives, the gate that decides whether it applies, the four conventions that ship as
built-in strategies, and the codegen those strategies render. The class of a target, and not a
declaration or an option, decides which form builds it: see the `target-construction` capability.

The governing constraint is that the engine learns nothing. A builder call is a single expression with N
inputs — structurally identical to a constructor call — so builder support is expressed entirely as one n-ary
`Rule` per assembly, carrying one `member` premise per declared child. That single-rule shape is what makes
totality enforceable: an unsatisfied premise makes the plan partial, and partials dominate weight in the cost,
so a declared mapping can never be silently optimised away. No builder-specific SPI type exists, which is why
a company with an in-house convention ships its own strategy the same way the built-ins do.

## Requirements

### Requirement: The engine gains no knowledge of builders

The expansion engine, cost fold, plan extraction, and code-generation stage SHALL remain entirely free of builder vocabulary: a builder operation SHALL be indistinguishable from a constructor operation at the operation boundary. No engine class SHALL reference a builder or a builder convention.

#### Scenario: The engine treats a builder operation like any other assembly
- **WHEN** the engine asks for the premises of a builder strategy's `Rule`
- **THEN** it answers each member premise exactly as it answers those of `ConstructorCall`, with no builder-specific branch

#### Scenario: No engine source names a builder
- **WHEN** the `processor` module's sources are inspected
- **THEN** no class in the expansion, extraction, or generation stages references a builder type or a builder convention

### Requirement: Four builder conventions ship as built-in strategies

The `percolate-strategies-builtin` module SHALL ship four concrete `Construction` implementations in its assembly feature package, each registered with `@AutoService(Extension.class)` and each recognising one builder convention:

- `FluentBuilder` — a static no-argument `builder()` on the target, single-argument setters named exactly after the child (`name(v)`), and a no-argument `build()` returning the target. Covers Lombok `@Builder`, AutoValue, and most hand-written builders.
- `ProtobufBuilder` — a static no-argument `newBuilder()` on the target, setters named `setName(v)`, and a no-argument `build()` returning the target.
- `WithBuilder` — a static no-argument `builder()` on the target, setters named `withName(v)`, and a no-argument `build()` returning the target.
- `SideLocatedBuilder` — a separate builder type named `<Target>Builder` residing alongside the target, instantiated through an accessible no-argument constructor, setters named exactly after the child, and a no-argument `build()` returning the target.

Each strategy SHALL resolve the builder type, its setters, and its terminal method using only the existing `ResolveCtx` seam queries. The builder type, its entry point, its matched setters, and its `build()` method SHALL all be accessible from the generated class (see `member-access`). A type variable of the builder type or of the entry point SHALL get the type argument of the target at its place.

#### Scenario: A Lombok-style builder is assembled
- **WHEN** `Person` exposes `static PersonBuilder builder()`, `PersonBuilder.name(String)`, `PersonBuilder.age(int)`, and `PersonBuilder.build()` returning `Person`
- **THEN** `FluentBuilder` offers an operation rendering `Person.builder().name(…).age(…).build()`

#### Scenario: A protobuf-style builder is assembled
- **WHEN** `Person` exposes `static Builder newBuilder()`, `Builder.setName(String)`, `Builder.setAge(int)`, and `Builder.build()` returning `Person`
- **THEN** `ProtobufBuilder` offers an operation rendering `Person.newBuilder().setName(…).setAge(…).build()`

#### Scenario: A with-style builder is assembled
- **WHEN** `Person` exposes `static PersonBuilder builder()` and `PersonBuilder.withName(String)`
- **THEN** `WithBuilder` offers an operation rendering `Person.builder().withName(…).build()`

#### Scenario: A side-located builder is assembled
- **WHEN** a type `MyClassBuilder` sits beside `MyClass`, has an accessible no-argument constructor, single-argument setters named after the children, and `build()` returning `MyClass`
- **THEN** `SideLocatedBuilder` offers an operation rendering `new MyClassBuilder().name(…).build()`

#### Scenario: A builder of a generic class
- **WHEN** `Page<T>` has `static <T> PageBuilder<T> builder()`, and the target is a `Page<String>`
- **THEN** the generated code is `Page.<String>builder()…build()`

#### Scenario: A generic class with a builder of Lombok
- **WHEN** a generic class `Box<T>` of the same compilation has the Lombok annotation `@Builder`, and a mapper maps `Box<A>` to `Box<C>` with a method from `A` to `C`
- **THEN** the mapper compiles, and the generated code starts with `Box.<C>builder()`, independent of the order of the two annotation processors

#### Scenario: A private builder member declines
- **WHEN** a candidate builder type, its entry point, or its `build()` method is not accessible from the generated class
- **THEN** no builder strategy offers an operation for that target

#### Scenario: Strategies read only the existing seam
- **WHEN** the four builder strategies' sources are inspected
- **THEN** every type and member question routes through `ResolveCtx`
- **AND** no new method is added to `ResolveCtx` on their behalf

### Requirement: Builder support introduces no builder-specific SPI type

The `percolate-spi` module SHALL NOT gain any builder-shaped type — no `Assembler`, `BuilderShape`, `BuilderMutator`, or equivalent — for this capability. Each builder strategy SHALL implement `Construction`.

A third party SHALL be able to add an in-house builder convention by shipping its own `@AutoService(Extension.class)` implementation on the processor path, with no core registration, no SPI change, and no engine change. Where the shipped strategies converge on common plumbing, a shared base MAY be extracted into `percolate-strategies-builtin`; it SHALL NOT be published from `percolate-spi` unless a third party demonstrably needs to subclass it.

#### Scenario: The SPI module gains no builder type
- **WHEN** `percolate-spi`'s public surface is inspected after this change
- **THEN** it declares no type whose name or documentation describes a builder

#### Scenario: A third-party convention needs no core change
- **WHEN** an external module ships a `Construction` recognising an in-house builder convention
- **THEN** it is discovered by `ServiceLoader` and participates in expansion with no change to `percolate-spi`, `percolate-processor`, or `percolate-strategies-builtin`

### Requirement: Builder codegen renders one wrapped chained expression

The code of a builder strategy SHALL render a single expression chaining the entry point, one setter call per declared child, and the terminal `build()`. Every chain continuation SHALL carry a JavaPoet `$Z` wrap marker so long generated chains wrap at call boundaries.

Setter calls SHALL be emitted in the demand's declared-children iteration order, which is insertion-ordered, so generated output is deterministic across builds.

Builder arguments SHALL be hoisted to named locals by the existing hoist plan, with no builder-specific handling — a rule with two or more premises already qualifies.

#### Scenario: The chain carries wrap markers
- **WHEN** a builder operation renders with three declared children
- **THEN** a `$Z` wrap marker precedes each setter call and the terminal `build()` call

#### Scenario: Setter order is deterministic
- **WHEN** the same mapper is compiled twice with declared children `{name, age}`
- **THEN** both compilations render the setter calls in the same order

#### Scenario: Arguments hoist like constructor arguments
- **WHEN** a builder rule with two or more premises is generated
- **THEN** each premise's value materialises as a named local, exactly as for a constructor call

### Requirement: Builder assembly is a single n-ary rule

A builder-assembled target SHALL be produced by exactly **one** `Rule` carrying one `member` premise per declared child and rendering one chained output expression. A builder strategy SHALL NOT decompose the builder into separate chained rules for the factory call, the individual setter calls, and the terminal `build()`.

The reason is structural, not stylistic. Totality is enforced only by the member premises of a single rule: an unsatisfied premise makes the plan partial, and `Cost` is the lexicographic vector `(partials, weight)` in which partials dominate absolutely. If each setter were its own rule, omitting one would not be a partial — it would merely be a shorter, cheaper chain — so the cheapest-plan search would silently drop a declared mapping. A `Builder → Builder` step also carries no member identity, so declared children could not be attached to setter steps at all.

#### Scenario: Every declared child becomes a member premise of one rule
- **WHEN** a builder strategy matches a demand for `Person` whose declared children are `{name, age}`
- **THEN** it emits exactly one `Rule` for `Person`
- **AND** that rule carries exactly two premises, `Premise.member("name", …)` and `Premise.member("age", …)`

#### Scenario: A declared child cannot be optimised out of the plan
- **WHEN** the plan for a builder-assembled `Person` with declared children `{name, age}` is extracted
- **AND** no producer exists for `age`
- **THEN** the operation is partial rather than a cheaper complete plan that omits the `age` setter
- **AND** the partial dominates weight in the cost comparison

#### Scenario: No per-setter operation is emitted
- **WHEN** the operations emitted for a builder-assembled demand are inspected
- **THEN** no rule has the builder type as its target
- **AND** no rule represents a single setter call
