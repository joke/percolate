# Spec Delta

## MODIFIED Requirements

### Requirement: Declared options unconsumed by the winning plan are diagnosed

After plan extraction, the processor SHALL compute the **consumed set** as the union of consumed inputs stamped
on the operations of the **winning** (chosen-producer) plan for a binding, and SHALL compute the **declared
set** as every input attached to that binding. Every input in `declared − consumed` SHALL be reported as a
compile **error** at that input's own `Subject`, stating that it was declared and had no effect. An input
consumed by a non-winning candidate SHALL NOT count as consumed — the diagnostic reflects what the generated
code actually does. The target of a binding SHALL be found through the chosen producers only. A target that is not in the
plan has an empty consumed set.

The comparison SHALL be a set difference over opaque inputs. The stage performing it SHALL NOT name, enumerate,
or interpret any key, and SHALL contain no key constants.

#### Scenario: A misapplied input is reported
- **WHEN** a binding declares an input keyed `zone` producing a `String` target, and the winning plan is a plain
  `String → String` assignment that consumed nothing
- **THEN** the processor reports a compile error positioned at that input, stating it had no effect

#### Scenario: A consumed input raises no diagnostic
- **WHEN** a binding declares an input keyed `zone` producing a `LocalDate` from an `Instant`, and the winning
  plan crosses the zone bridge which stamped that input consumed
- **THEN** no unconsumed-input diagnostic is reported

#### Scenario: An absent input is never diagnosed
- **WHEN** a binding declares no inputs
- **THEN** the declared set is empty and no unconsumed-input diagnostic is possible

#### Scenario: An unconsumed structured entry is reported at its own token
- **WHEN** a `@MapEnum` entry names a target constant the strategy cannot use, so it is never stamped
- **THEN** an error is reported positioned at that entry, and the sibling entries that were consumed are not reported

#### Scenario: The consumption stage names no key
- **WHEN** the stage computing `declared − consumed` is inspected
- **THEN** it declares no key constant and branches on no key name

#### Scenario: A rival operation for the same target has no effect
- **WHEN** two constructors declare the same name with different types, and only the plan of the rejected one uses the option
- **THEN** the option is reported as an option without an effect
