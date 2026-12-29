# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: A strategy answers for one goal`
- TO: `### Requirement: A strategy answers only its question`

## ADDED Requirements

### Requirement: The processor does not compile against the built-in strategies

The `processor` module SHALL declare `strategies-builtin` only as `runtimeOnly`, so that the built-in extensions are found only through the `ServiceLoader`.

#### Scenario: Processor declares strategies-builtin as runtimeOnly
- **WHEN** `processor/build.gradle` is inspected
- **THEN** it declares `runtimeOnly project(':strategies-builtin')`, and no `compile`, `implementation` or `api` configuration mentions `:strategies-builtin`

### Requirement: A spec proves the registration of each built-in extension

A unit spec of `strategies-builtin` SHALL load the service `Extension`, and SHALL assert for each role that it finds exactly the built-in classes of this role. It SHALL NOT use the expansion pipeline.

#### Scenario: Each role
- **WHEN** the spec loads the extensions of a role
- **THEN** it finds each built-in class of this role, and no other one

#### Scenario: The built-in containers
- **WHEN** the spec loads the containers
- **THEN** it finds `ListContainer`, `SetContainer`, `ArrayContainer`, `StreamContainer` and `OptionalContainer`

### Requirement: Each built-in extension has the role of its question

The built-in strategies SHALL have these roles. Conversions: numbers, primitives, texts, date and time, enums and constants. Constructions: the constructor, the setters and the four builders. Accessors: the getter, the method and the field. Each other built-in strategy SHALL be a `RuleStrategy`. A strategy that gives only conversion steps SHALL NOT be a `RuleStrategy`.

#### Scenario: A conversion
- **WHEN** the class `BigNumberConversion` is inspected
- **THEN** it implements `Conversion` and is registered for `Extension`

#### Scenario: A structural strategy
- **WHEN** the class `SequenceMapping` is inspected
- **THEN** it implements `RuleStrategy` and is registered for `Extension`

### Requirement: The use of a value is a rule of its own

`DirectAssign` SHALL emit one identity `Rule` for each goal whose source and target are no container that percolate copies (see `container-expansion`): the label `assign`, the weight `Weights.NOOP`, and one `source` premise with the type and the nullness of the target. The rule SHALL apply only if the source fits this premise.

#### Scenario: DirectAssign emits a zero-cost identity for the goal
- **WHEN** `DirectAssign` is asked for a goal with a type that percolate does not copy
- **THEN** it emits one `Rule` of weight `Weights.NOOP` with a single `source` premise

#### Scenario: DirectAssign makes no offer for a copied container
- **WHEN** `DirectAssign` is asked for a goal with a `List`, `Set`, `Collection`, `Map` or an array
- **THEN** it emits no rule, and the strategy for the copy emits one with a non-null premise

## MODIFIED Requirements

### Requirement: SPI package isolation

The percolate-spi Gradle module SHALL ship a package `io.github.joke.percolate.spi` containing exactly the strategy-author surface: `Extension` and the interfaces for its roles (see `extension-roles`): `Conversion`, `Construction`, `Accessor`, `Sequence` and `Presence` (both a `Container`), `TextForm`, `DirectiveReader` and `RuleStrategy`; the immutable question and answer types (`Goal`, `Premise`, `Rule`, `ConversionStep`, `Refusal`, `Decline`, `Read`, `Shape`, `Answer`, `Place`, `Nullability`); the `ResolveCtx` interface; the codegen interfaces (`Codegen`, `OperationCodegen`, `ScopeCodegen`, `BodyCodegen`, `IncomingValues`); the `Receiver` / `ThisReceiver` / `CallableMethods` / `MethodCandidate` / `ResolvedMethod` types; and the `Weights` utility. The module SHALL depend only on JDK types plus the relocated `percolate-javapoet` module — the codegen interface surface's `CodeBlock` is `io.github.joke.percolate.javapoet.CodeBlock` (see `javapoet-relocation`). It SHALL NOT depend on `com.palantir.javapoet`, `percolate-annotations`, or `percolate-processor`.

The package SHALL NOT contain `ExpansionStrategy`, `NonNullContent`, `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, `ScopeTransition`, `SourceStep`, or `ElementSeed` — these are removed or replaced by the `Goal` / `Rule` / `Premise` / `OperationCodegen` surface.

The package SHALL declare `@NullMarked` via `package-info.java`.

Built-in strategies SHALL ship from a separate Gradle module `percolate-strategies-builtin` whose only compile dependency is `percolate-spi`. They SHALL NOT import any class from `io.github.joke.percolate.processor.internal.graph` or `io.github.joke.percolate.processor.internal.stages.expand`. This invariant SHALL be enforced structurally by the module compile graph: `percolate-strategies-builtin`'s `build.gradle` declares no compile dependency on `percolate-processor`.

#### Scenario: spi package has @NullMarked
- **WHEN** the source of `spi/src/main/java/io/github/joke/percolate/spi/package-info.java` is inspected
- **THEN** the package declaration carries `@org.jspecify.annotations.NullMarked`

#### Scenario: retired SPI types do not exist
- **WHEN** the `io.github.joke.percolate.spi` package source tree is inspected
- **THEN** no class or enum named `ExpansionStrategy`, `NonNullContent`, `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, or `ScopeTransition` exists

#### Scenario: result and context types are present
- **WHEN** the `io.github.joke.percolate.spi` package is inspected
- **THEN** the types `Goal`, `Rule`, `Premise`, `Refusal`, `Read` and the codegen interfaces `Codegen` / `OperationCodegen` / `ScopeCodegen` are present

#### Scenario: Built-in strategies have no forbidden imports
- **WHEN** the import statements of the built-in strategies are inspected
- **THEN** none reference any class in `io.github.joke.percolate.processor.internal.graph.*` or `io.github.joke.percolate.processor.internal.stages.expand.*`

#### Scenario: SPI module has no dependency on annotations or processor
- **WHEN** `spi/build.gradle` is inspected
- **THEN** it declares neither `project(':annotations')` nor `project(':processor')` on any `compile` / `implementation` / `api` configuration
- **AND** its only non-JDK `api` dependency is `project(':percolate-javapoet')`, and it declares no dependency on `com.palantir.javapoet:javapoet`

### Requirement: The order of the strategies has no effect on the plan

The list of each role SHALL be sorted by the ascending class name, so that the output is repeatable. The order SHALL NOT have an effect on the selected plan, and no kind of strategy SHALL run before a different kind.

#### Scenario: Provided strategy list is one sorted list
- **WHEN** Dagger provides the list of a role for a round
- **THEN** the list contains every registered extension of the role, sorted by ascending `getClass().getName()`

#### Scenario: A reversed list gives the same code
- **WHEN** a mapper is compiled with each list in the opposite order
- **THEN** the generated code is identical

### Requirement: A strategy answers only its question

A strategy SHALL decide only from the question of its role and the type seam: a conversion and a strategy for rules from a goal, a form of construction from a type, and an accessor from a type and one segment. It SHALL NOT see other goals, other strategies or the graph.

#### Scenario: A conversion
- **WHEN** a strategy converts a `String` to a `UUID`
- **THEN** it answers a goal with the target `UUID` and names `String` as the type that it needs

#### Scenario: An element type
- **WHEN** a strategy maps the elements of its own container type
- **THEN** it reads the element type from the source of the goal and writes no type variable

### Requirement: A strategy reads one step of a source path

The answer for a segment SHALL contain the type of the value, its nullness, a weight and the code for the access. An accessor SHALL describe only the read of a present object. For an object that can be absent, percolate SHALL read the segment only if the object is present, and the value SHALL be nullable (see `source-path-resolution`).

#### Scenario: An own accessor
- **WHEN** a strategy reads the segment `x` of a `Node` with `node.get("x")`
- **THEN** a path through a `Node` works at each depth, also after a nullable step, and the strategy contains no code for an absent `Node`

### Requirement: Defaults, null-safe mappings and accessors are strategies

The default for an absent value, the null-safe mapping and the source accessors SHALL be ordinary extensions, registered through the `ServiceLoader`. The first two SHALL be strategies for rules and read only the goal. An accessor SHALL give one `Read` for one segment of one parent.

#### Scenario: The nullness strategies are service-loadable
- **WHEN** the strategies for rules are enumerated
- **THEN** it contains the strategy for defaults and the strategy for the null-safe mapping

#### Scenario: A default accepts a produced value
- **WHEN** the source has not the target type, a rule can give it as `NULLABLE`, and a default is declared
- **THEN** the default consumes the result of that rule

#### Scenario: An accessor reads one segment
- **WHEN** the engine reads the `street` segment of `address.street`
- **THEN** an accessor strategy gives one `Read` of `getStreet()` from the type of `address`

### Requirement: A strategy states the form of a type

A form of construction SHALL answer how a type is built with a `Shape`: the order of its form, its properties with their names, types, whether each is required and whether a complete mapping demands it, and the rule for the properties that are supplied. A shape SHALL NOT depend on the declarations of a mapper. A `Goal` SHALL NOT tell a strategy which parts of the target an author declared.

A strategy that reads segments of a source path SHALL be able to list the segments of a type, for the text of an error.

#### Scenario: A form of a third party
- **WHEN** a strategy of a third party gives a shape with an order below that of each built-in form
- **THEN** its form builds the type, without a change of the processor

#### Scenario: Two forms of the same order
- **WHEN** two strategies give a shape of the same lowest order for one type
- **THEN** the compilation fails, and the error names both strategies

## REMOVED Requirements

### Requirement: Strategies are discovered through one ServiceLoader call
**Reason**: There is still one call, but for the service `Extension`, and the roles are found from the interfaces.
**Migration**: See "An extension is registered one time" in `extension-roles`, and "The processor does not compile against the built-in strategies".

### Requirement: Built-in service registration smoke spec
**Reason**: It asserted one list for one interface, and the absence of classes that were removed long ago.
**Migration**: See "A spec proves the registration of each built-in extension".

### Requirement: Strategy author mixins
**Reason**: A conversion and an accessor are roles with an interface, so the base classes have no use.
**Migration**: Implement `Conversion` or `Accessor` as an interface. See `extension-roles`.

### Requirement: A module can declare types whose content is never null
**Reason**: The service `NonNullContent` repeated what the container states.
**Migration**: Remove the service. The content of a presence type is never `null`, and that of a sequence is not if `acceptsNullElements` is false. See `container-codegen-spi`.

### Requirement: An exception of a strategy names the strategy
**Reason**: It applies to each extension now.
**Migration**: See "An exception of an extension names the extension" in `extension-roles`.

### Requirement: A strategy declares its options
**Reason**: It applies to each extension now.
**Migration**: See "Each extension declares its options" in `extension-roles`.

### Requirement: Each built-in strategy binds to ExpansionStrategy
**Reason**: `ExpansionStrategy` is removed.
**Migration**: See "Each built-in extension has the role of its question" and "The use of a value is a rule of its own".
