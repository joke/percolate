# Spec Delta

## ADDED Requirements

### Requirement: The manual documents the mapping of subtypes

The manual SHALL have a page for `@MapSubtype` in the section for conversions, in the module of its strategy. It SHALL show the declaration, the order of the branches, both ways to declare a value without a branch, and sealed types. Each example SHALL come from a compiled mapper.

#### Scenario: Both kinds of source
- **WHEN** a developer reads the page
- **THEN** it shows one sealed source, and one source that needs an "otherwise"

#### Scenario: The limits
- **WHEN** a developer reads the page
- **THEN** it says that percolate does not find the subtypes itself, and that the `@Map` lines of the method do not apply to a branch

### Requirement: The switches reference documents the forms for subtypes

The reference of the compile-time switches SHALL say which code `percolate.switch.style` gives for `@MapSubtype` at each source level.

#### Scenario: The generated forms
- **WHEN** a developer reads the section for `percolate.switch.style`
- **THEN** it shows the `switch` for Java 21 and the `instanceof` form, and says that `arrow` has an effect for subtypes only from Java 21
