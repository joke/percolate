# Spec Delta

## MODIFIED Requirements

### Requirement: Declared children are never ignored

If a target has declared children, a rule SHALL supply it only from these children, or SHALL be a null-safe mapping around such a rule. Declared branches for subtypes come before them. A direct use of the source, a conversion or the call of a method SHALL NOT supply it. A conversion can pass the children on to its input. It SHALL NOT be used if the source of the target already has the type of the target, because it would ignore the source.

#### Scenario: Two properties are exchanged
- **WHEN** a method from `Point` to `Point` declares `x` from `p.y` and `y` from `p.x`
- **THEN** the generated code creates a new `Point` with the exchanged values

#### Scenario: A source that already has the target type
- **WHEN** a target declares children, and its source already has the type of the target
- **THEN** the target is built from the children, and no conversion of the source ignores them

#### Scenario: One property is replaced
- **WHEN** a method from `Point` to `Point` declares `x` from `p.x` and a constant for `y`
- **THEN** the generated code creates a new `Point` with the constant

#### Scenario: Children beside branches
- **WHEN** a method declares a branch for `Dog` and a `@Map` for each property of its target
- **THEN** a value that is no `Dog` is mapped from these children only
