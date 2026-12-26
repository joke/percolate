# Spec Delta

## ADDED Requirements

### Requirement: The error names the nearest reason

If the return value of a method has no plan, the processor SHALL report one error for the method. It SHALL search from the return value along the rules without a solution, and SHALL use the text of the nearest refusal. A refusal that is only a fallback SHALL be used only if no other one exists. If there is no refusal, the error SHALL name the target and the missing type.

#### Scenario: A refusal in an element
- **WHEN** a conversion with a `@Nullable` result feeds the elements of a null-marked `List`
- **THEN** the error states that the result can be null, and names the target

#### Scenario: No refusal
- **WHEN** no strategy converts an `Instant` to a `Color`
- **THEN** the error names the target and both types

### Requirement: An ambiguity is a compile error that names each route

The processor SHALL report one error for each ambiguous goal of the selected plan, and SHALL NOT generate the mapper. The error SHALL name the mapper method, the target, the type of the goal and each equal route. For a method call it SHALL name the method and its declaring type. The error SHALL be transient, as a missing plan is, so its position is the mapper type. A method without a plan SHALL give no ambiguity error.

#### Scenario: The message names both methods
- **WHEN** `a(UUID)` and `b(UUID)` are equal for the target `name`
- **THEN** the error is at the mapper type and names the target `name`, `a` and `b`

#### Scenario: A shared goal is reported one time
- **WHEN** two parts of the plan use the same ambiguous goal
- **THEN** one error is reported

#### Scenario: No plan exists
- **WHEN** a method has no plan and contains two equal rules
- **THEN** only the error about the missing plan is reported

## MODIFIED Requirements

### Requirement: Diagnostics anchor on the MapperContext.mapperType

The realisation renderer SHALL **record** its outcome as diagnostic values on the per-mapper context rather
than emitting, marked **transient** — an unreachable goal may become reachable in a later round once an
upstream processor has generated the missing member.

The generic "no plan" message, which is not tied to a single binding, SHALL carry `Subjects.none()` and
therefore resolve to the mapper `TypeElement` at emission: an unreachable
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

### Requirement: The realisation renderer is the single renderer for refusals

The realisation renderer SHALL be the only component that turns recorded refusals into diagnostics. For an
unreachable return value, it SHALL report the refusals of the selected goal **instead of** its generic "no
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
- **WHEN** a reachable goal carries a refusal
- **THEN** no diagnostic is produced for it

## REMOVED Requirements

### Requirement: Diagnostics walk unsatisfied demands
**Reason**: It describes a walk over values with locations.
**Migration**: See "The error names the nearest reason".

### Requirement: Closest-miss is the deepest unsatisfied port chain
**Reason**: It describes a walk over values with locations.
**Migration**: See "The error names the nearest reason".

### Requirement: An ambiguity is a compile error that names its routes
**Reason**: Replaced by "An ambiguity is a compile error that names each route", which states the behaviour in the terms of goals and rules.
**Migration**: None for users.
