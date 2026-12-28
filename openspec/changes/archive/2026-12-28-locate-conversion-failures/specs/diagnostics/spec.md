# Spec Delta

## MODIFIED Requirements

### Requirement: A diagnostic SHALL be a value whose position is independent of its attribution

The processor SHALL represent a diagnostic as a value carrying a **severity**, an opaque **position**
(`Subject`), a **message**, a list of **related locations**, each with a `Subject` and a text, and a **permanent** flag. A diagnostic SHALL be **attributed** to the unit of work
that produced it — the mapper whose pipeline was running — by being collected on that mapper's context, never
by inference from the position's enclosing element.

Position and attribution SHALL be independent: a diagnostic MAY be positioned at any element, including a
parameter of an inherited method declared in another compilation unit, without affecting which mapper it is
attributed to.

#### Scenario: A diagnostic positioned outside the mapper is still attributed to it
- **WHEN** a diagnostic is positioned at a parameter of an inherited candidate method declared in a supertype in another compilation unit
- **THEN** it is attributed to the mapper being processed, and that mapper reports having errors

#### Scenario: Attribution does not depend on element containment
- **WHEN** the attribution of a diagnostic is determined
- **THEN** no `Element.getEnclosingElement()` comparison participates in the decision

#### Scenario: A mapper's error state is a query on its own collection
- **WHEN** a stage asks whether the mapper it is processing already has errors
- **THEN** the answer is derived from that mapper's collected diagnostics, with no global registry consulted

### Requirement: Diagnostics SHALL be emitted at one flush point

Exactly one component SHALL write to the `Messager`. Stages, strategies, readers, and the engine SHALL record
diagnostic values and SHALL NOT emit. The emitter SHALL resolve each diagnostic's `Subject` into the
`Element`, `AnnotationMirror`, and `AnnotationValue` the `Messager` requires, falling back to the mapper
`TypeElement` for a subject that names no token.

The emitter SHALL emit each related location of a diagnostic as a note, directly after the diagnostic.

Diagnostics for one mapper SHALL be emitted together once that mapper's outcome is final. Emission order across
mappers is not specified.

#### Scenario: Only the emitter writes to the Messager
- **WHEN** the processor's sources are searched for `Messager` usage
- **THEN** exactly one class invokes `printMessage`

#### Scenario: A positioned subject resolves to its token
- **WHEN** a diagnostic carries a subject built from an element, mirror, and annotation value
- **THEN** the emitted message carries all three, so an IDE underlines the written literal

#### Scenario: A subject naming no token falls back to the mapper type
- **WHEN** a diagnostic carries `Subjects.none()`
- **THEN** the emitted message is positioned at the mapper `TypeElement`

#### Scenario: A pipeline failure still reports what was found
- **WHEN** a stage throws part-way through a mapper's pipeline
- **THEN** the diagnostics collected before the failure are still emitted

#### Scenario: Notes follow their error
- **WHEN** an error has two related locations
- **THEN** the emitter prints the error and then two notes, each with the position of its location
