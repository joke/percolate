# Spec Delta

## ADDED Requirements

### Requirement: A container states once if its content can be null

The content of a presence type SHALL never be `null`. A sequence SHALL state if it accepts `null` elements. Percolate SHALL derive from this alone the nullness of the type argument (see `nullability`) and which values can go into the container.

#### Scenario: A sequence that refuses null
- **WHEN** the sequence `Seq` of a third party does not accept `null` elements, a mapper without a mark declares `Seq<String>`, and `percolate.nullness.default` is `nullable`
- **THEN** the elements are non-null, and the module of `Seq` declares nothing else

#### Scenario: A presence type
- **WHEN** a mapper without a mark declares `Maybe<String>` with a presence type of a third party, and `percolate.nullness.default` is `nullable`
- **THEN** the content is non-null

## MODIFIED Requirements

### Requirement: A container is a sequence or a presence type

The SPI SHALL have two explicit kinds of container. A sequence SHALL state how it is opened into an intermediate type, how it is closed, how it is copied and if it accepts `null` elements. A presence type SHALL state how a value is wrapped, how its value or `null` is read, and how a function is applied to its value. A strategy author SHALL write one class for each container type, and SHALL state its type one time, by its name.

#### Scenario: An own sequence
- **WHEN** an author declares the sequence `Seq<T>`
- **THEN** percolate maps `List<A>` to `Seq<C>`, `Seq<A>` to `Seq<C>`, and nested sequences

#### Scenario: An own presence type
- **WHEN** an author declares the presence type `Maybe<T>`
- **THEN** it behaves as `Optional` in each case of `mapping-structure`

#### Scenario: A class that extends a container
- **WHEN** a source has the type `Names`, which extends `Seq<String>`
- **THEN** percolate uses it as a `Seq<String>`, and the author states nothing for this

#### Scenario: No effect on other mappers
- **WHEN** `Maybe` is on the processor path, and a mapper maps `List<@Nullable Integer>` to `List<Long>`
- **THEN** the compilation fails as without `Maybe`
