# Spec Delta

## MODIFIED Requirements

### Requirement: Nullness SHALL be resolved by exactly one rule

Exactly one component SHALL decide a construct's nullness. No other component SHALL infer nullness by matching an
annotation's name, simple or qualified. In particular, debug and rendering code SHALL consult the resolver's
answer through the graph rather than re-deriving it.

#### Scenario: The debug renderer does not re-derive nullness
- **WHEN** the dump renderer displays a type's nullness mark
- **THEN** it reads the nullness recorded on the graph, and matches no annotation name

#### Scenario: No second nullness rule exists
- **WHEN** the processor's sources are searched for annotation-name matching against a nullness annotation
- **THEN** only the single resolver implementation matches, and it does so through its configured annotation set

#### Scenario: Scoping rules are honoured everywhere
- **WHEN** a type in a `@NullMarked` scope carries no explicit annotation
- **THEN** every component reporting its nullness agrees with the resolver, including debug output
