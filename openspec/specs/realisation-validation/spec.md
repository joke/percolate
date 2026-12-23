# Realisation Validation Spec

## Purpose

This spec defines the post-expansion validation stage that emits diagnostics for demands that did not satisfy. `RealisationDiagnosticsStage` walks unsatisfied demands — a `Value` with no reachable (finite-cost) producer, or an `Operation` naming its unsatisfied ports — and produces user-facing error messages with closest-miss information. It is also the single renderer for **refusals**: where a strategy, a bound or a constraint recorded a reason on the demanded `Value`, that reason is rendered at the deepest miss in place of the generic no-producer line.

The validation model is **demand-driven, not topology-driven**: the engine derives, via the plan-extraction minimum-cost fold, which Values and Operations are reachable (finite cost). The validation stage's job is to translate the unsatisfied demands into actionable diagnostics — closest-miss is the deepest unsatisfied port chain — not to re-derive realisability from edge inspection.

## Requirements

### Requirement: Diagnostics anchor on the MapperContext.mapperType

The realisation renderer SHALL **record** its outcome as diagnostic values on the per-mapper context rather
than emitting, marked **transient** — an unreachable demand may become reachable in a later round once an
upstream processor has generated the missing member.

The generic "no plan" message, which is not tied to a single binding, SHALL carry `Subjects.none()` and
therefore resolve to the mapper `TypeElement` at emission: with the demand work-list model an unreachable
target often crosses multiple bindings and conversion hops, so the mapper class name is the stable locus. A
rendered **refusal**, by contrast, SHALL carry the subject the refusal itself supplied and is not anchored at
the mapper type.

#### Scenario: The generic message anchors at the mapper type
- **WHEN** a recorded generic realisation diagnostic is emitted
- **THEN** it is positioned at the mapper's `TypeElement`

#### Scenario: A rendered refusal anchors at its own subject
- **WHEN** a recorded refusal is emitted
- **THEN** it is positioned at the token the refusal's subject names, which may lie outside the mapper type

#### Scenario: Realisation diagnostics are transient
- **WHEN** the renderer records a generic "no plan" outcome
- **THEN** the diagnostic is marked transient, so an otherwise clean mapper is deferred to a later round

### Requirement: Diagnostics walk unsatisfied demands

`RealisationDiagnosticsStage` SHALL walk the unsatisfied demands after expansion: a method whose
**seeded return-root `Value`** (the graph-recorded return root per `graph-expansion`, **not** every
`Value` at the empty-path return location) is **unreachable** contributes a closest-miss message
naming the unresolved target. Over-emitted typed siblings that merely share the return location —
e.g. a dead `Set<E>`/`Optional<E>`/scalar `E` candidate minted while the real return is `List<E>` —
SHALL NOT be treated as return roots and SHALL NOT contribute a message. "Unsatisfied" SHALL mean
**infinite extraction cost** — a `Value` with no finite-cost producer — queried through the
extracted plan (`reachable(value) == false`); there is no stored SAT predicate and no group outcome
records.

The stage SHALL **record** what it collects as `Diagnostic` values on the `MapperContext` and SHALL emit
nothing itself; emission is owned by `MapperStep` and flushed at one point. The generic "no plan" message
SHALL be recorded as **transient**, since a later round may still realise the mapper. When the mapper already
carries an error (`ctx.hasErrors()`) the stage SHALL record nothing — a targeted earlier diagnostic already
explains the failure.

#### Scenario: Unsatisfiable method is recorded, not emitted in-stage
- **WHEN** expansion ends with a method's seeded return-root unreachable (infinite extraction cost)
- **THEN** `RealisationDiagnosticsStage` records one closest-miss message naming the unresolved
  return-root target (its location label) and the deepest-miss demand onto `MapperContext`
- **AND** it emits nothing through the `Messager` itself
- **AND** code generation skips the mapper without throwing

#### Scenario: The generic message is transient
- **WHEN** the stage records a "no plan" message and nothing else has recorded a permanent diagnostic
- **THEN** the mapper is deferred rather than consumed, and the message is not emitted in that round

#### Scenario: An earlier targeted diagnostic suppresses the recorded message
- **WHEN** the mapper already has an error (e.g. a constant coercion failure or a rejected declaration)
- **THEN** `RealisationDiagnosticsStage` records no "no plan" message (it returns early on `ctx.hasErrors()`)

#### Scenario: Dead typed siblings at the return location are not recorded
- **WHEN** a container-return method's seeded root `List<E>` is reachable but over-emission left
  unreachable typed siblings (`Set<E>`, `Optional<E>`, scalar `E`, the source-side element types, …)
  at the same return location
- **THEN** no `no plan for tgt[]` message is recorded for any of those siblings; only an unreachable
  *seeded* return root is ever recorded

### Requirement: Closest-miss is the deepest unsatisfied port chain

For an unsatisfied return root, the diagnostic SHALL first search the unreachable values for a recorded refusal.
The search SHALL start at the return root, SHALL follow each unreachable producer to its unreachable ports and to
the return root of its child scope, and SHALL select the nearest value with a refusal. A refusal that was recorded
as a fallback SHALL be selected only if no other refusal exists and its value has the location of the deepest miss.

If no refusal is selected, the diagnostic SHALL include a closest-miss walk: follow an **unreachable** producer
`Operation` (the first in deterministic `Operation.id()` order) and descend its **first unreachable port** `Value` at
each step, down to the deepest demand that has no reachable producer at all. The message SHALL then name the
unresolved root target, the deepest-miss demand and its type, with a hint that a `@Map`-annotated method producing
that type is likely missing.

#### Scenario: Missing source names the starving demand
- **WHEN** `new Address(int number, String street)` is UNSAT because no binding feeds `street`
- **THEN** the diagnostic names the unresolved root target and the deepest-miss demand for `street`
  (its location label and `String` type), reporting it as having no producer in the graph

#### Scenario: A contradiction in a list element
- **WHEN** a `@Nullable` conversion result feeds the elements of a null-marked `List<B>`
- **THEN** the error names the conversion method and does not name an intermediate type such as `Stream`

#### Scenario: A self-call is a fallback
- **WHEN** a method has no plan, a self-call was refused, and a null contradiction was recorded
- **THEN** only the null contradiction is reported

#### Scenario: A self-call does not explain a missing member
- **WHEN** a mapper declares `@Map(target = "name", source = "user.id") View view(User user)`, and only the conversion for `name` is missing
- **THEN** the error names `name`, and it does not state that a conversion from `User` to `View` is missing

### Requirement: The realisation renderer is the single renderer for refusals

The realisation renderer SHALL be the only component that turns recorded refusals into diagnostics. For an
unreachable return root, it SHALL report the refusals of the selected `Value` **instead of** its generic "no
producer" message, each positioned at the refusal's own `Subject`. When no refusal is selected, the generic message
SHALL be reported unchanged.

The renderer SHALL treat a refusal as opaque text, a position, and the declaration of whether it is a fallback. The
component that records the refusal makes this declaration. The renderer SHALL NOT inspect, classify, or special-case a
refusal by its origin.

#### Scenario: Refusals replace the generic message at the miss
- **WHEN** the deepest miss for an unreachable return root carries two refusals
- **THEN** both are reported, each at its own subject, and the generic "no plan for …" message is not reported for that root

#### Scenario: A miss with no refusal keeps the generic message
- **WHEN** no unreachable value of the method carries a refusal that can be selected
- **THEN** the generic message naming the miss and its type is reported unchanged

#### Scenario: An intermediate has the refusal of its demand
- **WHEN** a `List<B>` demand carries a refusal, and the deepest miss is its intermediate `Stream<B>` without a refusal
- **THEN** the refusal of the `List<B>` demand is reported

#### Scenario: A refusal at a different location does not explain the miss
- **WHEN** the return value carries only a fallback refusal, and the deepest miss is its member `name` without a refusal
- **THEN** the generic message names `name`

#### Scenario: The renderer does not classify refusals
- **WHEN** the renderer processes a refusal
- **THEN** it reads only the message, the subject and the fallback declaration, branching on neither the producing strategy nor the refusal's cause

#### Scenario: Refusals off the miss chain are not rendered
- **WHEN** a reachable `Value` carries a refusal
- **THEN** no diagnostic is produced for it

### Requirement: An endless cycle between mapper methods is an error

The processor SHALL report an error when the winning plans of generated mapper methods call each other in a cycle and no call in the cycle reads a part of its source through an accessor. The error SHALL name the methods in the cycle and SHALL be positioned at the mapper type. A mapper with such an error SHALL NOT be generated.

#### Scenario: Two container methods call each other
- **WHEN** a mapper declares `Flux<B> f(Flux<A>)` and `Mono<B> m(Mono<A>)` and has no conversion from `A` to `B`
- **THEN** the compilation fails with one error that names `f` and `m`

#### Scenario: Recursion over children is valid
- **WHEN** `List<V> all(List<N>)` calls `V map(N)` for each element, and `map` calls `all` with the children of its parameter
- **THEN** no cycle error is reported

### Requirement: A return value without a source is a specific error

If a return value has no directive, no declared children and no implicit source, and no plan exists, the error SHALL state that the source of the return value is not declared. It SHALL name each parameter that the author can use and SHALL show `@Map(source = "…")` as the solution. The generic "no plan" message SHALL NOT replace it. The error SHALL name the method, because an error of a deferred mapper is positioned at the mapper type (see `processor`).

#### Scenario: Two mapped parameters
- **WHEN** a mapper declares `String text(UUID id, String other)` without a directive
- **THEN** the error names the method `text`, `id` and `other`, and shows `@Map(source = "id")`

#### Scenario: A container with two mapped parameters
- **WHEN** a mapper declares `List<String> list(List<String> a, List<String> b)` without a directive
- **THEN** the error names `a` and `b`, and it does not name an intermediate type such as `Stream`

#### Scenario: Only an ambient parameter
- **WHEN** a mapper declares `String text(@Ambient String prefix)` without a directive
- **THEN** the error states that the return value has no source and names `prefix`

#### Scenario: A constant return value
- **WHEN** a method with two mapped parameters declares `@Map(constant = "x")`
- **THEN** the compilation succeeds

### Requirement: The self-call error names the missing conversion

If a method has no plan because only a call of itself has the correct types, the error SHALL name the type of the source and the type of the return value, and SHALL state that a conversion between them is missing. It SHALL name only the source of the return value, and not the other parameters.

#### Scenario: A scalar conversion is missing
- **WHEN** a mapper declares `String text(UUID id, @Ambient Locale locale)` and no conversion exists
- **THEN** the error states that a conversion from `UUID` to `String` is missing, and it does not name `Locale`

#### Scenario: An element conversion is missing
- **WHEN** a mapper declares a method from `List<A>` to `List<B>` and no conversion from `A` to `B` exists
- **THEN** the error also names a conversion of the element type as a solution

### Requirement: An ambiguity is a compile error that names its routes

The processor SHALL report one error for each ambiguous value of the selected plan, and SHALL NOT generate the mapper. The error SHALL name the mapper method, the target, the type of the value and each equal route. For a method call it SHALL name the method and its declaring type. The error SHALL be transient, as a missing plan is, so its position is the mapper type. A method without a plan SHALL give no ambiguity error.

#### Scenario: The message names both methods
- **WHEN** `a(UUID)` and `b(UUID)` are equal for the target `name`
- **THEN** the error is at the mapper type and names the target `name`, `a` and `b`

#### Scenario: A shared value is reported one time
- **WHEN** two parts of the plan use the same ambiguous value
- **THEN** one error is reported

#### Scenario: No plan exists
- **WHEN** a method has no plan and contains two equal producers
- **THEN** only the error about the missing plan is reported

### Requirement: An option without an effect needs a plan

The processor SHALL report an option without an effect only for a method that has a plan. If the method has no plan, only the reason for the missing plan SHALL be reported.

#### Scenario: A default that cannot be converted
- **WHEN** a binding declares `defaultValue = "abc"` for an `int` target
- **THEN** the error states that `abc` cannot be converted, and no error states that the default has no effect

#### Scenario: A contradiction next to a default
- **WHEN** one target has a null contradiction and a different target has a valid default
- **THEN** only the contradiction is reported
