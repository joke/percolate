# Spec Delta

## MODIFIED Requirements

### Requirement: Diagnostics anchor on the MapperContext.mapperType

The realisation renderer SHALL **record** its outcome as diagnostic values on the per-mapper context rather
than emitting, marked **transient** — an unreachable goal may become reachable in a later round once an
upstream processor has generated the missing member.

The error of a missing plan SHALL stand at the declaration that leads to the gap, else at the method. An error
with a refusal that supplies a subject SHALL stand at that subject. A subject that names no element resolves to
the mapper type.

#### Scenario: The generic message anchors at the mapper type
- **WHEN** a recorded generic realisation diagnostic has no declaration and no method element
- **THEN** it is positioned at the mapper's `TypeElement`

#### Scenario: A rendered refusal anchors at its own subject
- **WHEN** a recorded refusal is emitted
- **THEN** it is positioned at the token the refusal's subject names, which may lie outside the mapper type

#### Scenario: Realisation diagnostics are transient
- **WHEN** the renderer records a missing plan
- **THEN** the diagnostic is marked transient, so an otherwise clean mapper is deferred to a later round

### Requirement: The realisation renderer is the single renderer for refusals

The realisation renderer SHALL be the only component that turns recorded refusals and declines into diagnostics.
It SHALL treat each as a reason, a correction, a position and the declaration of whether it is a fallback. It
SHALL NOT inspect, classify, or special-case one by its origin.

#### Scenario: Refusals replace the generic message at the miss
- **WHEN** the last goal of the chain carries two refusals
- **THEN** both are shown as routes, and the headline is not the one of a missing conversion

#### Scenario: A miss with no refusal keeps the generic message
- **WHEN** no goal of the chain carries a refusal that can be selected
- **THEN** the headline is the one of a missing conversion, with both types

#### Scenario: An intermediate has the refusal of its demand
- **WHEN** a `List<B>` demand carries a refusal, and the deepest miss is its intermediate `Stream<B>` without a refusal
- **THEN** the refusal of the `List<B>` demand is reported

#### Scenario: A refusal at a different location does not explain the miss
- **WHEN** the return value carries only a fallback refusal, and the deepest miss is its member `name` without a refusal
- **THEN** the headline names `name`

#### Scenario: The renderer does not classify refusals
- **WHEN** the renderer processes a refusal
- **THEN** it reads only its values, branching on neither the producing strategy nor the refusal's cause

#### Scenario: Refusals off the miss chain are not rendered
- **WHEN** a reachable goal carries a refusal
- **THEN** no diagnostic is produced for it

### Requirement: The error names the nearest reason

If the return value of a method has no plan, the processor SHALL report one error for the method, or one for each branch without a plan. The headline SHALL use the nearest refusal along the chain. A refusal that is only a fallback SHALL be used only if no other one exists. If there is no refusal, the headline SHALL name the target and the missing type.

#### Scenario: A refusal in an element
- **WHEN** a conversion with a `@Nullable` result feeds the elements of a null-marked `List`
- **THEN** the error states that the result can be null, and names the target

#### Scenario: No refusal
- **WHEN** no strategy converts an `Instant` to a `Color`
- **THEN** the error names the target and both types
