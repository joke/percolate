# Spec Delta

## ADDED Requirements

### Requirement: A strategy states the form of a type

An `ExpansionStrategy` SHALL be able to answer how a type is built with a `Shape`: the order of its form, its properties with their names, types, whether each is required and whether a complete mapping demands it, and the rule for the properties that are supplied. A shape SHALL NOT depend on the declarations of a mapper. A `Goal` SHALL NOT tell a strategy which parts of the target an author declared.

A strategy that reads segments of a source path SHALL be able to list the segments of a type, for the text of an error.

#### Scenario: A form of a third party
- **WHEN** a strategy of a third party gives a shape with an order below that of each built-in form
- **THEN** its form builds the type, without a change of the processor

#### Scenario: Two forms of the same order
- **WHEN** two strategies give a shape of the same lowest order for one type
- **THEN** the compilation fails, and the error names both strategies

## MODIFIED Requirements

### Requirement: ResolveCtx exposes processor options through one generic keyed lookup

`ResolveCtx` SHALL expose exactly one processor-option accessor, `Optional<String> option(String key)`, returning the raw value declared for `key` in `processingEnv.getOptions()` or empty when the option is unset. It SHALL NOT declare any option accessor named after, or typed for, a particular feature.

`ProcessorOptions` in the `processor` module remains the parsing and validation owner; the seam is only how a strategy reaches a value. A strategy SHALL interpret its own option's raw value — the engine continues to make no code-generation or selection choice from any option.

A strategy or codegen that needs an option value SHALL read it through this lookup. Adding a feature that consumes a processor option SHALL NOT widen the seam.

#### Scenario: A strategy reads its own option by key
- **WHEN** a strategy calls `ctx.option("percolate.time.zone")` and the option is set to `UTC`
- **THEN** the seam returns `Optional.of("UTC")`

#### Scenario: An unset option yields empty
- **WHEN** a strategy calls `ctx.option(key)` for a key absent from the compiler options
- **THEN** the seam returns `Optional.empty()`

#### Scenario: The seam declares no feature-named option accessor
- **WHEN** the `ResolveCtx` interface is inspected
- **THEN** `option(String)` is its only processor-option method
- **AND** it declares no `configuredTimeZone()`, no `constructionPreference()`, and no other per-feature option accessor

#### Scenario: A new option-consuming feature does not widen the seam
- **WHEN** a feature that reads a processor option is added
- **THEN** it reads through `option(String)` and adds no method to `ResolveCtx`
