# Spec Delta

## ADDED Requirements

### Requirement: An option without an effect needs a plan

The processor SHALL report an option without an effect only for a method that has a plan. If the method has no plan, only the reason for the missing plan SHALL be reported.

#### Scenario: A default that cannot be converted
- **WHEN** a binding declares `defaultValue = "abc"` for an `int` target
- **THEN** the error states that `abc` cannot be converted, and no error states that the default has no effect

#### Scenario: A contradiction next to a default
- **WHEN** one target has a null contradiction and a different target has a valid default
- **THEN** only the contradiction is reported

## MODIFIED Requirements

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
