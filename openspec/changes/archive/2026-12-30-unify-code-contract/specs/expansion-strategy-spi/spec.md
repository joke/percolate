# Spec Delta

## MODIFIED Requirements

### Requirement: SPI package isolation

The percolate-spi Gradle module SHALL ship a package `io.github.joke.percolate.spi` containing exactly the strategy-author surface: `Extension` and the interfaces for its roles (see `extension-roles`): `Conversion`, `Construction`, `Accessor`, `Sequence` and `Presence` (both a `Container`), `TextForm`, `DirectiveReader` and `RuleStrategy`; the immutable question and answer types (`Goal`, `Premise`, `Rule`, `ConversionStep`, `Refusal`, `Decline`, `Read`, `Shape`, `Answer`, `Place`, `Nullability`); the `ResolveCtx` interface; the contract for generated code (`Codegen`, `CodeContext`, `Body`, see `generated-code-contract`); the `Receiver` / `ThisReceiver` / `CallableMethods` / `MethodCandidate` / `ResolvedMethod` types; and the `Weights` utility. The module SHALL depend only on JDK types plus the relocated `percolate-javapoet` module — the `CodeBlock` of generated code is `io.github.joke.percolate.javapoet.CodeBlock` (see `javapoet-relocation`). It SHALL NOT depend on `com.palantir.javapoet`, `percolate-annotations`, or `percolate-processor`.

The package SHALL NOT contain `OperationCodegen`, `BodyCodegen`, `ScopeCodegen`, `EntryCodegen`, `BranchCodegen`, `IncomingValues`, `ExpansionStrategy`, `NonNullContent`, `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, `ScopeTransition`, `SourceStep`, or `ElementSeed` — these are removed or replaced by the `Goal` / `Rule` / `Premise` / `Codegen` surface.

The package SHALL declare `@NullMarked` via `package-info.java`.

Built-in strategies SHALL ship from a separate Gradle module `percolate-strategies-builtin` whose only compile dependency is `percolate-spi`. They SHALL NOT import any class from `io.github.joke.percolate.processor.internal.graph` or `io.github.joke.percolate.processor.internal.stages.expand`. This invariant SHALL be enforced structurally by the module compile graph: `percolate-strategies-builtin`'s `build.gradle` declares no compile dependency on `percolate-processor`.

#### Scenario: spi package has @NullMarked
- **WHEN** the source of `spi/src/main/java/io/github/joke/percolate/spi/package-info.java` is inspected
- **THEN** the package declaration carries `@org.jspecify.annotations.NullMarked`

#### Scenario: retired SPI types do not exist
- **WHEN** the `io.github.joke.percolate.spi` package source tree is inspected
- **THEN** no class or enum named `OperationCodegen`, `BodyCodegen`, `ScopeCodegen`, `EntryCodegen`, `BranchCodegen`, `IncomingValues`, `ExpansionStrategy`, `NonNullContent`, `ExpansionStep`, `Slot`, `Frontier`, `EdgeCodegen`, `GroupCodegen`, `VarNames`, `Intent`, `ElementScope`, `Bridge`, `GroupTarget`, `PathSegmentResolver`, `BridgeStep`, `GroupBuild`, `ResolvedSegment`, or `ScopeTransition` exists

#### Scenario: result and context types are present
- **WHEN** the `io.github.joke.percolate.spi` package is inspected
- **THEN** the types `Goal`, `Rule`, `Premise`, `Refusal`, `Read` and the interfaces `Codegen` / `CodeContext` / `Body` are present

#### Scenario: Built-in strategies have no forbidden imports
- **WHEN** the import statements of the built-in strategies are inspected
- **THEN** none reference any class in `io.github.joke.percolate.processor.internal.graph.*` or `io.github.joke.percolate.processor.internal.stages.expand.*`

#### Scenario: SPI module has no dependency on annotations or processor
- **WHEN** `spi/build.gradle` is inspected
- **THEN** it declares neither `project(':annotations')` nor `project(':processor')` on any `compile` / `implementation` / `api` configuration
- **AND** its only non-JDK `api` dependency is `project(':percolate-javapoet')`, and it declares no dependency on `com.palantir.javapoet:javapoet`

### Requirement: A rule states what it needs

A rule SHALL have a label, a weight, its code and its premises. A premise SHALL be one of: the same source as a different type, the source as it is, a function for each element, a function for a present value, an ambient value, a parameter of the mapper method by its name, a declared child of the target, the source as one of its subtypes, or the declared target for a source without a branch. The premises of one rule SHALL have different names. A rule SHALL be able to state that it can throw for a valid value.

#### Scenario: A function for each element
- **WHEN** a rule needs a function from `A` to `B` for each element
- **THEN** its code gets a complete lambda or the body for one element

#### Scenario: Two premises with one name
- **WHEN** a strategy gives a rule with two premises that have the name `value`
- **THEN** the compilation fails with an error that names the extension, the step and `value`

#### Scenario: A rule that can throw
- **WHEN** one rule can throw and a different rule of the goal cannot
- **THEN** the rule that cannot throw is selected, also with a higher weight

#### Scenario: A premise for a source without a branch
- **WHEN** a rule needs the declared target for a source without a branch, and the author declared none
- **THEN** the rule is refused with the reason that the strategy gives

#### Scenario: A parameter by its name
- **WHEN** a rule needs the parameter `settings` as a type `S`, and the mapper method has `settings` with a different type
- **THEN** percolate converts the parameter, and the strategy does not see the parameters of the mapper method

## REMOVED Requirements

### Requirement: Codegen surface omits VarNames and LoopContainerCodegen

**Reason**: It describes the split into interfaces that is removed.

**Migration**: See "There is one contract for generated code" in `generated-code-contract`.

### Requirement: BodyCodegen gives a complete method body

**Reason**: Statements are a form of the one contract, and they can also stand below the return value.

**Migration**: `Codegen.statements`. See "A code states its form" in `generated-code-contract`.

### Requirement: The render context of a BodyCodegen

**Reason**: Each code gets the source version.

**Migration**: See "There is one contract for generated code" in `generated-code-contract`.

### Requirement: A rule can render branches

**Reason**: A branch is a body of a premise, as each other body.

**Migration**: `Rule.of` with the kind `BRANCH`. See "A code can use a body in two ways" in `generated-code-contract`.
