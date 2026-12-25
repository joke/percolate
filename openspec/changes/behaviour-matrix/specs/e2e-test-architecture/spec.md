# Spec Delta

## MODIFIED Requirements

### Requirement: The manual defines the end-to-end test set

There SHALL be two kinds of end-to-end tests: the examples of the manual, and the behaviour matrix (see the `behaviour-matrix` capability). Outside the behaviour matrix, the documented feature set SHALL determine which end-to-end tests exist: every e2e SHALL be a documented feature's example, and no e2e SHALL be added purely to raise coverage. This layer of examples SHALL be deliberately non-exhaustive — one **witness per user-facing mechanism**, not one per type combination — because the container and conversion mechanisms are parametric over their type arguments. Exhaustive coverage of branches and type-tables SHALL be the responsibility of the unit + pitest layer, not the layer of examples. The behaviour matrix SHALL cover combinations of types only where the observable behaviour of the combination is in question.

#### Scenario: An e2e maps to exactly one documented feature

- **WHEN** any surviving end-to-end spec outside the behaviour matrix is inspected
- **THEN** it backs exactly one manual section, and that section's shown example is the spec's fixture

#### Scenario: One witness covers a parametric mechanism

- **WHEN** the collections e2e are inspected
- **THEN** a single `List<X>→List<Y>` example witnesses same-kind element mapping, and no additional spec outside the behaviour matrix exists that merely varies the element types

#### Scenario: A combination of types belongs to the behaviour matrix

- **WHEN** a defect appears only for one combination of types, places or methods
- **THEN** a row of the behaviour matrix fixes it, and the manual gets no new example for it

### Requirement: Engine correctness is repatriated to unit tests, not carried by integration tests

No engine invariant SHALL rely solely on an integration/compile-test for its protection. A row of the behaviour matrix SHALL state observable behaviour and SHALL NOT replace the unit test of an engine invariant. Engine-correctness and diagnostics specs that previously lived in `strategies-builtin/.../e2e/` SHALL be repatriated to `processor` unit tests at the mock seam, or removed only where an existing unit test already covers the invariant. An e2e SHALL NOT be deleted before its invariant is demonstrably unit-covered — the mutation it implies is killed by a unit test.

#### Scenario: A correctness spec becomes a unit test before its e2e is removed

- **WHEN** an engine-correctness e2e (e.g. same-typed-source binding, getter-beats-field pruning, container-return self-bridge) is retired
- **THEN** a `processor` unit test asserting the same invariant already exists and fails under the corresponding mutation, and only then is the e2e deleted

#### Scenario: No surviving e2e is an engine-correctness test

- **WHEN** the surviving end-to-end specs outside the behaviour matrix are inspected
- **THEN** each backs a documented feature; none exists solely to assert an engine invariant or a compile diagnostic
