# Spec Delta

## MODIFIED Requirements

### Requirement: Input-root base case resolves against the Value's own scope

A single-segment `SourceLocation` (and, in a child scope, the element root) SHALL be a `LEAF` base case
materialised **lazily** on first reference, typed from the **input declaration of the demand's own scope** —
never a global current-method, and **without branching on the scope kind**. For a method scope the declaration
comes from a parameter (typed from the signature); for a child scope it is the element input (typed by
grounding-at-land when the first Operation that uses the scope lands). A forward descent SHALL root at this
scope input and read the root type from the scope's input declaration. Because a child scope is created only
when the first Operation that uses it lands — after grounding — and the type of the element is a part of its
identity, the root type is always concrete by the time any descent in that scope runs. There SHALL be no scope-kind branch in descent-root typing, source-binding, or grounding, and **no surviving
`AccessorResolver` component**. An input SHALL NOT be pre-seeded before expansion; when nothing references it, no
`Value` for it exists.

#### Scenario: Single-segment path binds the lazily-materialised input leaf
- **WHEN** a binding's source is just `p`
- **THEN** the supply is the input-root `LEAF` `Value` of the scope that owns the demand, created on first
  reference rather than pre-seeded, resolved through the scope's input declaration

#### Scenario: Descent-root typing does not branch on scope kind
- **WHEN** a descent's root segment is typed in a method scope versus a child (element) scope
- **THEN** both read the root type from the scope's input declaration, with no `instanceof MethodScope` branch
  and no `AccessorResolver`

#### Scenario: A child-scope descent root is concrete at scope birth
- **WHEN** a container element transform whose element type was bound by grounding-by-match descends a path from
  the element root
- **THEN** the element root's type is already concrete (fixed when the scope was created), so the descent
  reads it directly with no wait for grounding
