# Spec Delta

## ADDED Requirements

### Requirement: A container is a sequence or a presence type

The SPI SHALL have two explicit kinds of container. A sequence SHALL state how it is opened into an intermediate type, how it is closed, how it is copied and if it accepts `null` elements. A presence type SHALL state how a value is wrapped, how its value or `null` is read, and how a function is applied to its value. A strategy author SHALL write one class for each container type.

#### Scenario: An own sequence
- **WHEN** an author declares the sequence `Seq<T>`
- **THEN** percolate maps `List<A>` to `Seq<C>`, `Seq<A>` to `Seq<C>`, and nested sequences

#### Scenario: An own presence type
- **WHEN** an author declares the presence type `Maybe<T>`
- **THEN** it behaves as `Optional` in each case of `mapping-structure`

#### Scenario: No effect on other mappers
- **WHEN** `Maybe` is on the processor path, and a mapper maps `List<@Nullable Integer>` to `List<Long>`
- **THEN** the compilation fails as without `Maybe`

## REMOVED Requirements

### Requirement: Container-codegen handle family
**Reason**: The kind followed from the methods that an author implemented.
**Migration**: See "A container is a sequence or a presence type".

### Requirement: A single Container base; kind is emergent
**Reason**: A presence type could be opened as a sequence and lose empty elements.
**Migration**: See "A container is a sequence or a presence type".
