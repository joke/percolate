# Container Codegen SPI Spec

## Purpose

The container SPI is the seam through which a developer adds a container type, with one class that implements `Sequence` or `Presence`. The strategies make the rules and take the code of each operation from the container. Each operation gives a `Codegen`, or none if the container does not have it. So adding a container needs no change of the engine or of a strategy.

## Requirements

### Requirement: Container codegen handles attach to rules

The code of a container SHALL be the code of the rule that uses it, or a part of it. The code of a rule with a body SHALL
write the call of the container around the lambda that it gets. The engine SHALL own only the walk through the plan, and
SHALL get each text about a container from the code of a rule. A new container SHALL need no change of the engine.

#### Scenario: Handle weaves around the lambda
- **WHEN** the engine renders a rule of a container that has a body
- **THEN** the code of the rule gets the rendered plan of the premise as a lambda, and writes the call around it

#### Scenario: One class per container still suffices
- **WHEN** a developer adds support for a new container type
- **THEN** one class states the type and gives the code, and the engine does not change

#### Scenario: Nested containers nest lambdas
- **WHEN** the target is `List<List<B>>` from `List<List<A>>`
- **THEN** the body of the chosen lambda contains another lambda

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

### Requirement: Built-in containers use the public kinds

The built-in `List`, `Set`, array and `Stream` containers SHALL be sequences, and the built-in `Optional` container SHALL be a presence type. They SHALL use only the SPI that a developer uses, and they SHALL be discovered in the same way.

#### Scenario: The same service
- **WHEN** the containers are loaded through `ServiceLoader`
- **THEN** the built-in containers and the containers of a developer are in one list

### Requirement: A target sequence can read a source sequence itself

A sequence MAY read a source sequence of a different kind into its own intermediate type. Percolate SHALL then map the elements on that intermediate type, and SHALL open the source with its own operation if the target does not read it. A sequence reads no source itself by default.

#### Scenario: A sequence that reads the source
- **WHEN** a `List<A>` feeds a `Flux<C>`
- **THEN** the `Flux` reads the list, and the elements are converted on the `Flux`

#### Scenario: A sequence that does not read the source
- **WHEN** a `List<A>` feeds a `Set<C>`
- **THEN** the elements are converted on the stream of the list

### Requirement: A step can convert a key and a value

The SPI SHALL let a strategy give one step that converts two contents of its source, a key and a value. The code of the strategy SHALL state how a key and a value are read from an entry, and how the converted ones become the result. The engine SHALL contain no syntax of a map.

#### Scenario: The built-in map
- **WHEN** percolate maps a `Map<K, V>` to a `Map<K2, V2>`
- **THEN** the complete code around the two conversions comes from the strategy

#### Scenario: A map of a third party
- **WHEN** a strategy author gives such a step for an own type with keys and values
- **THEN** percolate converts its keys and values without a change of the engine

#### Scenario: Names in nested steps
- **WHEN** the value of a map is a map, and both are mapped entry by entry
- **THEN** each name in the generated code is unique in its method

### Requirement: A step can have a warning

A strategy SHALL be able to give a warning with a step. Percolate SHALL report it only if the step is a part of the plan of a generated method. It SHALL NOT change the selection and SHALL NOT stop the generation. The strategy SHALL get the place of the step, in the words of the author, for the text.

#### Scenario: The step is used
- **WHEN** the plan of a method contains a step with a warning
- **THEN** percolate reports the warning one time and generates the mapper

#### Scenario: The step is not used
- **WHEN** a different step is selected
- **THEN** percolate does not report the warning

### Requirement: A sequence gets the complete target

Each operation of a sequence that creates a value SHALL get the complete type of the target: the operation that closes a mapping, the one that wraps one value, and the one that copies. The sequence SHALL decide from it if the result can be changed. A sequence that ignores the mark SHALL work as before.

#### Scenario: The built-in list
- **WHEN** the built-in list closes a mapping, wraps a value or copies for a target that is marked as unmodifiable
- **THEN** each of the three results refuses a change

#### Scenario: A sequence of a third party
- **WHEN** a sequence of a third party does not examine the mark
- **THEN** a target with a mark compiles as without the mark

### Requirement: A container states once if its content can be null

The content of a presence type SHALL never be `null`. A sequence SHALL state if it accepts `null` elements. Percolate SHALL derive from this alone the nullness of the type argument (see `nullability`) and which values can go into the container.

#### Scenario: A sequence that refuses null
- **WHEN** the sequence `Seq` of a third party does not accept `null` elements, a mapper without a mark declares `Seq<String>`, and `percolate.nullness.default` is `nullable`
- **THEN** the elements are non-null, and the module of `Seq` declares nothing else

#### Scenario: A presence type
- **WHEN** a mapper without a mark declares `Maybe<String>` with a presence type of a third party, and `percolate.nullness.default` is `nullable`
- **THEN** the content is non-null

### Requirement: An operation of a container is code that exists or not

Each operation of a container SHALL give its code without the value to which it is applied. An operation that a container does not have SHALL give no code. Percolate SHALL decide from this alone if a mapping is possible, and SHALL NOT render code for this decision.

#### Scenario: A sequence that cannot be made
- **WHEN** a sequence of a third party has no code to end a `java.util.stream.Stream`
- **THEN** a `List<A>` does not feed it, and percolate renders no code of the sequence

#### Scenario: A presence type that blocks
- **WHEN** a presence type has no code to read its value, and a mapper maps it to a `@Nullable` value
- **THEN** percolate offers no mapping, and does not fail

### Requirement: A container states that its type is found from the place

A container SHALL be able to state for each operation that the compiler finds the type of the created value only from its place (see `generated-code-contract`). The built-in containers SHALL use the same statement.

#### Scenario: A container with a different class
- **WHEN** a container `Box` is created as `new BoxImpl<>(value)`, and states this
- **THEN** it can be the content of each other container
