# Code Generation Spec

## Purpose

`GenerateStage` is the final pipeline stage. It walks the **method plans** (see `plan-extraction`) and emits a `<Mapper>Impl` Java source file via JavaPoet, one per fully-realised `@Mapper`-annotated type. The stage does not change a plan, and it skips entire mappers on validation errors or exceptions so the processor never ships broken code. This spec pins the class shape, body composition algorithm, failure policy, and SPI implementations that downstream slices will additively extend.

## Requirements

### Requirement: GenerateStage pipeline stage

The processor SHALL ship a `GenerateStage` class in package `io.github.joke.percolate.processor.internal.stages.generate` implementing `Stage`. It SHALL be `@Inject`-constructed by Dagger via `@RequiredArgsConstructor(onConstructor_ = @Inject)` and provided through `ProcessorModule`'s ordered `List<Stage>` provision such that it runs as the *last* stage in `Pipeline.process(typeElement)`.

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

### Requirement: Generated class shape

For every `@Mapper`-annotated interface (or abstract class) `<Name>` for which `GenerateStage` emits code, the generated `JavaFile` SHALL contain a single top-level type with the following shape:

- **Package**: the same package as the `@Mapper`-annotated type.
- **Class name**: `<Name>Impl` where `<Name>` is the simple name of the `@Mapper`-annotated type. For a nested type, `<Name>` contains the simple names of its outer types, separated by `_`.
- **Visibility**: `public`.
- **Modifier**: `final` **iff** the `-Apercolate.classes.final` compiler option is `true`; absent by default. (Default changed: previously the class was unconditionally `final`.)
- **Annotations**: `@javax.annotation.processing.Generated("io.github.joke.percolate")`, followed by the class annotations of the selected component model (see the `component-models` capability). With the `default` model, `@Generated` is the only annotation.
- **Supertype clause**: `implements <Name>` (or `extends <Name>` if the `@Mapper` is an abstract class — slice-1 fixtures use interfaces).
- **Constructor**: a mapper without used types has exactly one `public` constructor, with an empty parameter list and an empty body. A mapper with used types has one `public` constructor with one parameter for each used type, in the order of `uses`, that assigns each parameter to its field. With the `default` component model, such a mapper also has a `public` constructor without parameters (see the `component-models` capability). A constructor carries the constructor annotations of the selected component model, and no other annotation. Its parameters are `final` iff `-Apercolate.parameters.final` is `true`.
- **Methods**: one `@Override`-annotated `public` method per abstract method discovered in the source `<Name>`, with the same signature (return type, parameter types and names, and varargs) as the abstract method, additionally `final` iff `-Apercolate.methods.final` is `true`, and with each parameter additionally `final` iff `-Apercolate.parameters.final` is `true`.

The class SHALL declare no nested types. It SHALL declare one `private final` instance field for each used type, and no other instance field. It MAY declare `private static final` fields **only** as strategy-requested hoisted members (see the member-hoisting requirement). The name of a used-type field SHALL NOT conflict with the name of a hoisted member. A mapper without used types whose strategies request no members SHALL declare no fields. Imports SHALL be managed by JavaPoet — no fully-qualified class references SHALL appear in the rendered source for any type that can be imported.

#### Scenario: Generated class for a trivial mapper with no finality options set

- **WHEN** the processor runs against an interface `package com.example; @Mapper public interface PersonMapper { Human map(Person person); }` whose graph is fully realised, with none of `percolate.classes.final`, `percolate.methods.final`, `percolate.parameters.final`, `percolate.component.model` set
- **THEN** the `Filer` receives a `JavaFile` whose package is `com.example` and whose top-level type is `PersonMapperImpl`
- **AND** the type is declared `public class PersonMapperImpl implements PersonMapper` (no `final` on the class)
- **AND** the type carries exactly the annotation `@Generated("io.github.joke.percolate")` (resolved to `javax.annotation.processing.Generated`)
- **AND** the type declares one public no-arg constructor with an empty body
- **AND** the type declares one method `@Override public Human map(Person person)` (no `final` on the method, no `final` on the parameter)
- **AND** the type declares no fields (no strategy requested a member)

#### Scenario: Imports are managed by JavaPoet

- **WHEN** the rendered source of a generated `<Name>Impl` is inspected
- **THEN** no `import` line declares a class from the same package as the generated type
- **AND** every reference to a class outside `java.lang` resolves through an `import` line or through a `ClassName`/`TypeName` JavaPoet construct
- **AND** no rendered source line contains the substring `java.lang.` (the JavaPoet-managed default import covers it)

#### Scenario: percolate.classes.final renders a final class

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.classes.final=true`
- **THEN** the generated type is declared `public final class PersonMapperImpl implements PersonMapper`

#### Scenario: percolate.methods.final renders final methods

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.methods.final=true`
- **THEN** the generated method is declared `@Override public final Human map(Person person)`

#### Scenario: percolate.parameters.final renders final parameters

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.parameters.final=true`
- **THEN** the generated method's parameter is declared `final Person person`

#### Scenario: The three finality switches compose independently

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.classes.final=true` and `-Apercolate.methods.final=true` but `-Apercolate.parameters.final` unset
- **THEN** the generated class is `final`, the generated method is `final`, and its parameter carries no `final` modifier

#### Scenario: A component model annotates the class and the constructor

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.component.model=jakarta`
- **THEN** the generated type carries `@Generated("io.github.joke.percolate")` followed by `@Singleton`
- **AND** its one public no-arg constructor carries `@Inject`
- **AND** the methods and fields are the same as without the option

#### Scenario: A used type gives a field and a constructor parameter

- **WHEN** the processor runs against `@Mapper(uses = CustomerMapper.class) interface OrderMapper` with `-Apercolate.component.model=jakarta`
- **THEN** the generated type declares the field `private final CustomerMapper customerMapper`
- **AND** its only constructor is `public`, has the parameter `CustomerMapper customerMapper`, and assigns it to the field

#### Scenario: Two used types have the same simple name

- **WHEN** a mapper uses `a.CustomerMapper` and `b.CustomerMapper`
- **THEN** the two fields have different names, and the generated class compiles

#### Scenario: Two nested mappers with one name

- **WHEN** `O1.In` and `O2.In` are `@Mapper` types of one package
- **THEN** the types `O1_InImpl` and `O2_InImpl` are generated

#### Scenario: A class name that is taken
- **WHEN** a nested mapper `Outer.Inner` and a type `Outer_InnerImpl` are in one package
- **THEN** the compilation fails, and the error states how the name of the class is made

#### Scenario: Varargs
- **WHEN** a mapper declares `List<String> map(String... a)`
- **THEN** the generated method has the parameter `String... a`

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

### Requirement: @Generated annotation

The generated class SHALL be annotated with `@javax.annotation.processing.Generated` (the JDK 9+ standard annotation). The annotation's single `value` SHALL be the string literal `"io.github.joke.percolate"` (the processor's package). No other annotation members SHALL be set.

The processor module SHALL NOT depend on `javax.annotation:javax.annotation-api` for this purpose — the JDK-shipped annotation is sufficient at Java 11+.

#### Scenario: Annotation FQN and value

- **WHEN** the rendered source of any generated `<Name>Impl` is inspected
- **THEN** the type carries an annotation whose FQN is `javax.annotation.processing.Generated`
- **AND** the annotation's `value` member equals `"io.github.joke.percolate"`

### Requirement: Per-mapper failure policy

`GenerateStage.run(ctx)` SHALL skip an entire mapper — emitting no `JavaFile` for that mapper — when either of these conditions holds:

1. `ctx.hasErrors()` returns `true` at the time `GenerateStage` runs.
2. Any exception is thrown during `BuildMethodBodies` or `AssembleMapperType` for that mapper.

For condition 2, `GenerateStage` SHALL catch the exception, record an error `Diagnostic` **marked permanent** (a code-generation failure cannot resolve in a later round) whose message is `"code generation failed: " + exception.getMessage()`, positioned at `Subjects.none()` so it resolves to the mapper type, and continue with the next mapper.

In neither case SHALL the stage emit a partial implementation, a stub class, or any other artifact bearing the `<Name>Impl` name. The "never ship broken code" principle takes precedence over "produce something the user can iterate on."

Per-mapper isolation SHALL hold: a skipped mapper SHALL NOT cause other mappers in the same processor round to be skipped. `MapperStep` dispatches each `@Mapper`-annotated `TypeElement` to `Pipeline.process(...)` independently, and `GenerateStage` SHALL preserve that isolation — which the per-mapper `MapperContext` now enforces structurally, there being no cross-mapper diagnostic state to leak.

#### Scenario: Validation error skips the entire mapper

- **WHEN** `ctx.hasErrors()` returns `true` on entry to `GenerateStage.run(ctx)`
- **THEN** `GenerateStage` returns without invoking `Filer.createSourceFile` for the mapper type
- **AND** no new diagnostic is added (the existing validation diagnostic stands)

#### Scenario: Exception during generation is caught and diagnosed

- **WHEN** `BuildMethodBodies` throws a `RuntimeException` while processing a mapper
- **THEN** `GenerateStage` catches the exception
- **AND** records an error `Diagnostic` whose message contains `"code generation failed"` plus the exception's message, resolving to the mapper type
- **AND** does not invoke `Filer.createSourceFile` for that mapper
- **AND** does not rethrow

#### Scenario: One failing mapper does not block others

- **WHEN** a processor round contains two `@Mapper` types `A` and `B`, where `A` has validation errors and `B` does not
- **THEN** `Filer.createSourceFile` is invoked for `BImpl`
- **AND** is not invoked for `AImpl`

### Requirement: IncomingValues runtime implementation

The processor module SHALL ship one package-private `IncomingValuesImpl` under `io.github.joke.percolate.processor.internal.stages.generate`, implementing the SPI `IncomingValues` interface. There SHALL be no `VarNames` implementation (the `VarNames` type has been removed from the codegen surface).

`IncomingValuesImpl` SHALL be constructed with an indexed `List<CodeBlock>` (for `byGroupPosition(int)`) and a `Map<String, CodeBlock>` (for `byName(String)` and `single()`). `single()` SHALL return the sole positional entry when the list has size 1; it MAY throw `IllegalStateException` if invoked when there is more than one positional entry.

#### Scenario: IncomingValues delegates by name and position

- **WHEN** an `IncomingValuesImpl` instance is constructed with `byName = {"firstName" → CB1, "lastName" → CB2}` and positional list `[CB1, CB2]`
- **THEN** `byName("firstName")` returns `CB1`
- **AND** `byName("lastName")` returns `CB2`
- **AND** `byGroupPosition(0)` returns `CB1`
- **AND** `byGroupPosition(1)` returns `CB2`

#### Scenario: IncomingValues single() returns the only positional entry

- **WHEN** an `IncomingValuesImpl` instance is constructed with a single-entry positional list `[CB]`
- **THEN** `single()` returns `CB`

#### Scenario: Codegen renders with only IncomingValues

- **WHEN** `BuildMethodBodies` invokes a producer's `OperationCodegen.render(...)`
- **THEN** the sole argument is an `IncomingValues` instance and no `VarNames` argument is passed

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

### Requirement: Documentation include tags are emitted under an opt-in option

When the `docTags` processor option is enabled, the generator SHALL bracket each generated **method as a
whole** — from its leading annotations/signature through its closing brace — with AsciiDoc include-tag
comments (`// tag::<methodName>[]` before the method, `// end::<methodName>[]` after the closing brace), so a
documentation build can `include::` that method's *complete* generated source by tag (signature and body, not
the body alone). When the option is absent (the default), the generator SHALL emit no such comments, leaving
generated source byte-for-byte as it is today — code a consumer compiles SHALL never carry documentation tags
unless the consumer opts in. Tag emission SHALL NOT alter the generated code's behaviour; it adds only comment
lines outside the method, which an AsciiDoc `include::` strips from the rendered snippet.

#### Scenario: Whole-method tags are emitted only with the option on
- **WHEN** a mapper is generated with the `docTags` option enabled
- **THEN** each generated method is bracketed by a `// tag::<methodName>[]` line preceding its annotations/signature and a `// end::<methodName>[]` line following its closing brace
- **AND** an `include::[tag=<methodName>]` of that source yields the complete method including its signature

#### Scenario: Default output carries no tags
- **WHEN** a mapper is generated without the `docTags` option
- **THEN** the generated source contains no documentation tag comments and is identical to the pre-option
  output

### Requirement: Conflicting class-member requests under one dedup key SHALL be an error

The processor SHALL report an error when two operations in the **winning** plan request a class member under the
same dedup key with a different field type or a different initializer, rather than silently emitting one member
and letting every requester share it. The message SHALL name the dedup key and both conflicting definitions, and
SHALL be marked permanent — a disagreement holds in every round.

Requests that agree on both field type and initializer SHALL continue to deduplicate to one member, as today.
The check SHALL be a comparison of declared facts over the chosen plan; it SHALL name no strategy and require
no SPI change.

#### Scenario: Two disagreeing requests are rejected
- **WHEN** two operations in the winning plan request the dedup key `fmt` with initializers `DateTimeFormatter.ofPattern("yyyy")` and `DateTimeFormatter.ofPattern("dd.MM")`
- **THEN** an error naming the key and both initializers is reported, and no implementation is generated

#### Scenario: Two requests differing only in field type are rejected
- **WHEN** two operations request one dedup key with different field types
- **THEN** an error naming the key and both field types is reported

#### Scenario: Agreeing requests still deduplicate
- **WHEN** several operations request one dedup key with an equal field type and an equal initializer
- **THEN** exactly one member is emitted and every requester references it, unchanged from today

#### Scenario: A conflict outside the winning plan is ignored
- **WHEN** two operations request one dedup key with different definitions but only one is reachable in the winning plan
- **THEN** no error is reported, because the generated code contains only the reachable request

#### Scenario: The conflict diagnostic is permanent
- **WHEN** a dedup-key conflict is reported
- **THEN** the diagnostic is marked permanent, so the mapper is consumed rather than deferred

### Requirement: A class-member conflict is positioned at the mapper type

A class member is a class-scoped resource with no owning declaration token, so its conflict diagnostic SHALL
carry `Subjects.none()` and resolve to the mapper `TypeElement`. The message SHALL carry the operation labels of
the conflicting requesters so the author can locate them.

#### Scenario: The conflict anchors at the mapper type
- **WHEN** a dedup-key conflict is emitted
- **THEN** it is positioned at the mapper's `TypeElement`

#### Scenario: The message identifies the requesters
- **WHEN** a dedup-key conflict is emitted
- **THEN** the message names the operation label of each conflicting requester

### Requirement: Generated methods use the resolved signature

A generated method SHALL declare the parameter types, the return type and the exception types that result from the type arguments of the mapper. It SHALL NOT refer to a type variable of a supertype.

#### Scenario: Method from a generic interface
- **WHEN** the mapper extends `BaseMapper<Customer, CustomerView>`, which declares `T map(S source)`
- **THEN** the generated class declares `public CustomerView map(Customer source)` with `@Override`

#### Scenario: Method from a generic superclass
- **WHEN** an abstract class mapper extends a generic abstract class with the type arguments `Customer` and `CustomerView`
- **THEN** the generated class overrides the inherited abstract method with these types, and compiles

### Requirement: A source expression is evaluated once in a null-safe mapping

The generated code of a null-safe mapping SHALL evaluate the source expression exactly one time.

#### Scenario: A getter is called once
- **WHEN** a nullable getter value passes through a conversion to a nullable target
- **THEN** the generated code contains one call of that getter for this binding

### Requirement: Names of null-safe lambdas do not collide

The parameter of each lambda of a null-safe mapping or a null-safe access SHALL have a name that no parameter of the method, no local variable and no enclosing lambda uses. No part of percolate SHALL write a fixed name for such a parameter.

#### Scenario: Two nullable steps in a list element
- **WHEN** the path of a binding inside an element mapping has two nullable steps
- **THEN** each lambda parameter has its own name, and the generated code compiles

#### Scenario: A parameter with the name present
- **WHEN** a method has the parameter `@Nullable Optional<In> present`, and a binding reads `present.name`
- **THEN** the generated code compiles, and gives `null` for an absent parameter and for an empty one

### Requirement: A complete method body renders inside a null-safe mapping

A production that renders a complete method body SHALL also be usable as the content of a null-safe mapping of a mapper method.

#### Scenario: A nullable enum method
- **WHEN** a mapper declares `@Nullable TargetEnum map(@Nullable SourceEnum e)`
- **THEN** the generated method returns `null` for `null`, converts each constant, and compiles for each switch style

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

### Requirement: The modifiers of generated members are options

The generate stage SHALL render the modifiers of every strategy-requested class member according to two independent compile-time processor options, both advertised by `getSupportedOptions()`:

- `percolate.helpers.visibility` — the member's access modifier. Accepted values are `private` (the default), `package`, `protected` and `public`. The value `package` emits no access modifier.
- `percolate.helpers.static` — when `true` (the default), each member is declared `static`.

The two options SHALL compose and SHALL apply to both member kinds. A requested **field** SHALL additionally always be `final`, which is not configurable, because a mutable shared field would change behaviour rather than style.

The defaults SHALL reproduce the previous unconditional `private static final` field exactly, so no existing generated output changes.

An unknown value SHALL be an error, as for each other option with a fixed list of values.

Neither option SHALL change **which** members are emitted, their dedup identity, their order, or their allocated names — only the modifiers. The style SHALL be invisible to strategies: a strategy declares a member request and references the member by dedup key, and cannot observe the modifiers the stage applied.

#### Scenario: Default style reproduces the previous output
- **WHEN** neither option is set
- **THEN** a requested field renders as `private static final DateTimeFormatter <name> = …;`
- **AND** a requested method renders as `private static <returnType> <name>(…)`

#### Scenario: Visibility is configurable
- **WHEN** `percolate.helpers.visibility=protected` is set
- **THEN** a requested method renders as `protected static <returnType> <name>(…)`

#### Scenario: Package visibility emits no access modifier
- **WHEN** `percolate.helpers.visibility=package` is set
- **THEN** a requested method declares no access modifier

#### Scenario: static is configurable
- **WHEN** `percolate.helpers.static=false` is set
- **THEN** a requested method renders without `static`
- **AND** a requested field renders as `private final …`

#### Scenario: The two options compose
- **WHEN** `percolate.helpers.visibility=public` and `percolate.helpers.static=false` are both set
- **THEN** a requested method renders as `public <returnType> <name>(…)`

#### Scenario: An unknown visibility is an error
- **WHEN** `-Apercolate.helpers.visibility=wombat` is set
- **THEN** the compilation fails, and the error names the option, the value and the permitted values

#### Scenario: The style does not change member selection
- **WHEN** the same mapper is generated under differing values of both options
- **THEN** the emitted members, their count, their dedup identity and their allocated names are the same in every case

### Requirement: A rule with branches renders one body for each branch

A rule with branches SHALL render the plan of each branch as a body of its own. A value that a branch needs SHALL be made only in this branch. The source SHALL be evaluated once. A name SHALL NOT hide a parameter or a local variable around it.

#### Scenario: A value for one branch
- **WHEN** only the "otherwise" reads a property of the source
- **THEN** the generated code reads it only in the "otherwise"

#### Scenario: A source that is read from a path
- **WHEN** the branches apply to the value at `owner.pet`
- **THEN** the generated code calls `getPet` one time

#### Scenario: A parameter with the name of a branch
- **WHEN** a method has an `@Ambient` parameter `dogDto`, and a branch has the source type `DogDto`
- **THEN** the variable of the branch has a different name, and the code compiles

### Requirement: Branches below the return value have a helper method

If a rule with branches stands where only an expression is possible, the engine SHALL render it as the body of a helper method. The helper method SHALL get the source and each parameter of the mapper method that a branch uses.

#### Scenario: A nullable source
- **WHEN** a method with a `@Nullable` source and a `@Nullable` target declares branches
- **THEN** a present value goes to a helper method, and `null` gives `null`

#### Scenario: An ambient value in a helper method
- **WHEN** a branch of this method needs an `@Ambient` value
- **THEN** the helper method has a parameter for it
