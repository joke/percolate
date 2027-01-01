# Spec Delta

## ADDED Requirements

### Requirement: A package of the SPI has one purpose

Each type of the SPI SHALL be in the subpackage of its purpose: `accessor`, `code`, `construction`, `container`, `conversion`, `directive`, `method` or `type`. The package `io.github.joke.percolate.spi` itself SHALL contain only the types that more than one role uses and that none of these purposes covers.

#### Scenario: The types of a role
- **WHEN** an author looks for the types of an accessor, a form of construction, a container or a reader
- **THEN** the interface of the role and the types that only this role gives or gets are in one package, such as `Accessor` and `Read` in `accessor`

#### Scenario: The answers to a goal
- **WHEN** the package `conversion` is inspected
- **THEN** it contains `Conversion`, `RuleStrategy` and `TextForm`, the question `Goal`, and all kinds of an `Answer`

#### Scenario: The shared types
- **WHEN** the package `io.github.joke.percolate.spi` is inspected without its subpackages
- **THEN** it contains exactly `Extension`, `CompilerOption`, `ResolveCtx`, `ExtensionQuestions`, `Subject`, `Subjects` and `Weights`

### Requirement: The service of the extensions keeps its name

The service for the registration of an extension SHALL be `io.github.joke.percolate.spi.Extension`.

#### Scenario: A registration by hand
- **WHEN** an artifact lists an extension in `META-INF/services/io.github.joke.percolate.spi.Extension`
- **THEN** percolate finds it

### Requirement: The hierarchy of the answers stays closed

Only the types of the SPI SHALL extend `Answer` and `ConversionAnswer`. An extension SHALL make an answer only with the factories of these types.

#### Scenario: A class of an extension
- **WHEN** a class outside of the SPI extends `Answer` or `ConversionAnswer`
- **THEN** it does not compile

## MODIFIED Requirements

### Requirement: SPI package isolation

The percolate-spi Gradle module SHALL ship the package `io.github.joke.percolate.spi` and its subpackages, which contain exactly the strategy-author surface: `Extension` and the interfaces for its roles (see `extension-roles`): `Conversion`, `Construction`, `Accessor`, `Sequence` and `Presence` (both a `Container`), `TextForm`, `DirectiveReader` and `RuleStrategy`; the sinks of a reader (`DirectiveSink`, `LevelSink`, `CallableSink`); the immutable question and answer types (`Goal`, `Premise`, `Rule`, `ConversionStep`, `Refusal`, `Decline`, `Read`, `Shape`, `Answer`, `Place`, `TypeUse`, `Nullability`, `Modifiability`); the `ResolveCtx` interface and the interfaces that it consists of (`TypeQuestions`, `MemberQuestions`, `ExtensionQuestions`); the contract for generated code (`Codegen`, `CodeContext`, `Body`, see `generated-code-contract`); the `Receiver` / `ThisReceiver` / `CallableMethods` / `MethodCandidate` / `CallParameter` / `ResolvedMethod` types; the types that these ones use; and the `Weights` utility. The module SHALL depend only on JDK types plus the relocated `percolate-javapoet` module — the `CodeBlock` of generated code is `io.github.joke.percolate.javapoet.CodeBlock` (see `javapoet-relocation`). It SHALL NOT depend on `com.palantir.javapoet`, `percolate-annotations`, or `percolate-processor`.

The packages SHALL NOT contain `SwitchStyle`, `OperationCodegen`, `BodyCodegen`, `ScopeCodegen`, `EntryCodegen`, `BranchCodegen`, `IncomingValues`, `ExpansionStrategy`, `NonNullContent`, `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, `ScopeTransition`, `SourceStep`, or `ElementSeed` — these are removed or replaced by the `Goal` / `Rule` / `Premise` / `Codegen` surface.

Each package SHALL be `@NullMarked` (see `null-marking`).

Built-in strategies SHALL ship from a separate Gradle module `percolate-strategies-builtin` whose only compile dependency is `percolate-spi`. They SHALL NOT import any class from `io.github.joke.percolate.processor.internal.graph` or `io.github.joke.percolate.processor.internal.stages.expand`. This invariant SHALL be enforced structurally by the module compile graph: `percolate-strategies-builtin`'s `build.gradle` declares no compile dependency on `percolate-processor`.

#### Scenario: spi package has @NullMarked
- **WHEN** the compiled classes of `spi` are inspected
- **THEN** each package has a `package-info.class` with `@org.jspecify.annotations.NullMarked`

#### Scenario: retired SPI types do not exist
- **WHEN** the source tree of the `io.github.joke.percolate.spi` package and its subpackages is inspected
- **THEN** no class or enum named `SwitchStyle`, `OperationCodegen`, `BodyCodegen`, `ScopeCodegen`, `EntryCodegen`, `BranchCodegen`, `IncomingValues`, `ExpansionStrategy`, `NonNullContent`, `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, or `ScopeTransition` exists

#### Scenario: result and context types are present
- **WHEN** the `io.github.joke.percolate.spi` package and its subpackages are inspected
- **THEN** the types `Goal`, `Rule`, `Premise`, `Refusal`, `Read` and the interfaces `Codegen` / `CodeContext` / `Body` are present

#### Scenario: Built-in strategies have no forbidden imports
- **WHEN** the import statements of the built-in strategies are inspected
- **THEN** none reference any class in `io.github.joke.percolate.processor.internal.graph.*` or `io.github.joke.percolate.processor.internal.stages.expand.*`

#### Scenario: SPI module has no dependency on annotations or processor
- **WHEN** `spi/build.gradle` is inspected
- **THEN** it declares neither `project(':annotations')` nor `project(':processor')` on any `compile` / `implementation` / `api` configuration
- **AND** its only non-JDK `api` dependency is `project(':percolate-javapoet')`, and it declares no dependency on `com.palantir.javapoet:javapoet`
