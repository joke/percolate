# Spec Delta

## MODIFIED Requirements

### Requirement: DirectiveReader is a service-loaded SPI role

The `percolate-spi` module SHALL define `io.github.joke.percolate.spi.directive.DirectiveReader`, discovered by
`ServiceLoader` as each other extension is (see `extension-roles`). A reader SHALL be handed one mapper
method and a `DirectiveSink` through `readMethod`, and SHALL translate the annotations it owns into sink calls.

A reader SHALL be the only party that reads a user-facing mapping annotation. The `processor` module SHALL NOT
read `@Map`, `@MapEnum`, or `@Ambient`; `@Mapper` remains core, read by the processor's own step, because it
decides **what to generate** rather than how a mapping behaves.

#### Scenario: Readers are discovered like strategies
- **WHEN** the processor starts a mapper
- **THEN** every `DirectiveReader` on the processor path is loaded via `ServiceLoader` and invoked once per abstract mapper method

#### Scenario: The processor reads no mapping annotation
- **WHEN** the `processor` module's sources are inspected
- **THEN** no class imports `@Map`, `@MapEnum`, or `@Ambient`, and only the mapper step imports `@Mapper`

#### Scenario: With no reader registered, mapping annotations are inert
- **WHEN** no `DirectiveReader` is on the processor path
- **THEN** a `@Map`-annotated method declares no bindings, and the mapper's realisation outcome reflects that — no core stage interprets the annotation
