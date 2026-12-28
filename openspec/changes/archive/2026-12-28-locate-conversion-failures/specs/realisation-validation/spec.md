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

### Requirement: A return value without a source is a specific error

If a return value has no directive, no declared children and no implicit source, and no plan exists, the error SHALL state that the source of the return value is not declared. It SHALL name each parameter that the author can use and SHALL show `@Map(source = "…")` as the solution. The error of a missing conversion SHALL NOT replace it. The error SHALL name the method.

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

If a method has no plan because only a call of itself has the correct types, the error SHALL name the type of the source and the type of the return value, and SHALL state that a conversion between them is missing. Apart from the signature of the method, it SHALL name only the source of the return value, and not the other parameters.

#### Scenario: A scalar conversion is missing
- **WHEN** a mapper declares `String text(UUID id, @Ambient Locale locale)` and no conversion exists
- **THEN** the error states that a conversion from `UUID` to `String` is missing, and it does not name `Locale` apart from the signature of the method

#### Scenario: An element conversion is missing
- **WHEN** a mapper declares a method from `List<A>` to `List<B>` and no conversion from `A` to `B` exists
- **THEN** the error also names a conversion of the element type as a solution

### Requirement: An ambiguity is a compile error that names each route

The processor SHALL report one error for each ambiguous goal of the selected plan, and SHALL NOT generate the mapper. The error SHALL name the mapper method, the target, the type of the goal and each equal route. For a method call it SHALL name the method and its declaring type. The error SHALL be transient, as a missing plan is, and SHALL stand at the mapper method. A method without a plan SHALL give no ambiguity error.

#### Scenario: The message names both methods
- **WHEN** `a(UUID)` and `b(UUID)` are equal for the target `name`
- **THEN** the error is at the mapper method and names the target `name`, `a` and `b`

#### Scenario: A shared goal is reported one time
- **WHEN** two parts of the plan use the same ambiguous goal
- **THEN** one error is reported

#### Scenario: No plan exists
- **WHEN** a method has no plan and contains two equal rules
- **THEN** only the error about the missing plan is reported
