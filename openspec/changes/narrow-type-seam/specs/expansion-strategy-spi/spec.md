# Spec Delta

## ADDED Requirements

### Requirement: A type is found by its name

`ResolveCtx` SHALL find a type by its qualified name, with the type arguments that the caller gives. The answer SHALL be a type that is not `null`-able, or empty if the compiler does not know the name. A name without type arguments SHALL give the raw type of a generic class. No question of `ResolveCtx` SHALL give `null`.

#### Scenario: A type with an argument
- **WHEN** a strategy asks for `java.util.Optional` with the argument `@Nullable A`
- **THEN** it gets a `NON_NULL` use of `Optional<A>` whose argument is `NULLABLE`

#### Scenario: A type that does not exist
- **WHEN** a strategy asks for `java.sql.Timestamp`, and the module `java.sql` is not available
- **THEN** the answer is empty

#### Scenario: A generic type without arguments
- **WHEN** a strategy asks for `java.util.Map` without arguments
- **THEN** it gets the raw type, which has no parts

#### Scenario: A wrong number of arguments
- **WHEN** a strategy asks for `java.util.Map` with one argument
- **THEN** an exception names the type and the arguments, because this is a defect of the strategy

### Requirement: The name of a comparison says if it reads the nullness

`fits` and `isAssignable` SHALL compare the types and the nullness of each part. `isSameType` and `isAssignableType` SHALL compare only the types. No two questions with the same name SHALL differ in this.

#### Scenario: Only the nullness of an element differs
- **WHEN** a strategy compares `List<@Nullable A>` with the needed `List<A>`
- **THEN** `isAssignableType` and `isSameType` say yes, and `isAssignable` and `fits` say no

#### Scenario: A subtype
- **WHEN** a strategy compares `ArrayList<A>` with the needed `List<A>`
- **THEN** `isAssignableType`, `isAssignable` and `fits` say yes, and `isSameType` says no

### Requirement: ResolveCtx consists of one interface for each purpose

`ResolveCtx` SHALL extend one interface for the questions about types, one for the members of a type, and one for the extensions on the processor path. A helper of an extension SHALL be able to take only the interface that it needs. An extension SHALL still get one `ResolveCtx`.

#### Scenario: A helper that only asks about types
- **WHEN** a helper takes the interface for types, and a strategy gives it its `ResolveCtx`
- **THEN** the code compiles without a cast

### Requirement: Each question and answer about a type is a type use

`ResolveCtx` SHALL be the one narrow, mockable seam for questions about types. A question about a type SHALL take a `TypeUse`, and an answer that is a type SHALL be a `TypeUse`. The only exception SHALL be `typeUse(type, declaration)`, which reads a type of the compiler at its declaration. If one question gives the answer of another one, the seam SHALL have only one of them.

#### Scenario: A question about a type takes the type use
- **WHEN** a strategy has the target of a goal and asks if it is a `java.util.List`
- **THEN** it gives `goal.target()` to the seam, and does not take the type of the compiler out of it

#### Scenario: The box and the erasure
- **WHEN** a strategy asks for the box of `int`, or for the erasure of `@Nullable List<A>`
- **THEN** it gets a `NON_NULL` use of `Integer`, or a `NULLABLE` use of `List` without parts

#### Scenario: A strategy without a type of the compiler
- **WHEN** an author writes a conversion between two classes of the JDK
- **THEN** it needs no import of `javax.lang.model.type.TypeMirror` or `javax.lang.model.util`

### Requirement: The seam exposes no service of the compiler

`ResolveCtx` SHALL NOT expose `Types` or `Elements` of the compiler, `typeSpace()`, `mapperType()` or `currentMethod()`, a second model of the type system, or a type from the packages of the engine. A type use only carries the type of the compiler, its nullness and its modifiability. `ResolveCtx` SHALL have only one accessor for processor options, `option(String)`.

#### Scenario: The methods of the seam
- **WHEN** `ResolveCtx` and the interfaces that it consists of are inspected
- **THEN** no signature has `Types`, `Elements` or a type from `processor.internal`, and no method is named `typeSpace`, `mapperType`, `currentMethod` or after an option

#### Scenario: A test of a strategy
- **WHEN** the unit tests are inspected
- **THEN** no test makes a `ResolveCtx` from a `Types` and an `Elements`

### Requirement: Only the engine asks the compiler

`CompileResolveCtx`, with the helpers in the type-boundary packages (see `module-boundaries`), SHALL be the only code that asks the compiler to answer a question of the seam. If the engine needs a comparison that no author needs, it SHALL ask a class of its own in such a package, and the seam SHALL NOT grow for it.

#### Scenario: A comparison that only the engine needs
- **WHEN** the engine compares two overloads as Java does, where an `int` is a subtype of a `long`
- **THEN** it asks its own class, and the seam has no question for it

### Requirement: A strategy reads a class through its members

A strategy SHALL read the constructors, methods, fields and enum constants of a class only through `members` and `everyMember` (see `member-access`). Each `Member` SHALL have the types of its use and the type variables that it declares itself. The declaration that it holds SHALL serve only for the position of an error.

#### Scenario: A member of a generic class
- **WHEN** a strategy calls `ctx.members` for a `Box<String>` that declares `T getValue()`
- **THEN** the member has the type `String`

#### Scenario: A type variable of a method
- **WHEN** a strategy reads the static method `<T> Builder<T> builder()`
- **THEN** the member gives `T` as a type use, which the strategy can compare with the argument of `Builder<T>`

### Requirement: ResolveCtx belongs to one mapper

The processor SHALL make one `ResolveCtx` for each mapper, after it knows the methods that this mapper can call. `callableMethods()` SHALL return the index of these methods, and never `null`. No accessor SHALL use a `ThreadLocal`.

#### Scenario: The methods of the mapper
- **WHEN** a strategy calls `ctx.callableMethods()`
- **THEN** it gets the index that the discovery stage made for the current mapper

#### Scenario: A mapper without such a method
- **WHEN** the discovery stage found no method that can be called
- **THEN** the index is empty, and it is not `null`

## MODIFIED Requirements

### Requirement: SPI package isolation

The percolate-spi Gradle module SHALL ship a package `io.github.joke.percolate.spi` containing exactly the strategy-author surface: `Extension` and the interfaces for its roles (see `extension-roles`): `Conversion`, `Construction`, `Accessor`, `Sequence` and `Presence` (both a `Container`), `TextForm`, `DirectiveReader` and `RuleStrategy`; the sinks of a reader (`DirectiveSink`, `LevelSink`, `CallableSink`); the immutable question and answer types (`Goal`, `Premise`, `Rule`, `ConversionStep`, `Refusal`, `Decline`, `Read`, `Shape`, `Answer`, `Place`, `TypeUse`, `Nullability`, `Modifiability`); the `ResolveCtx` interface and the interfaces that it consists of (`TypeQuestions`, `MemberQuestions`, `ExtensionQuestions`); the contract for generated code (`Codegen`, `CodeContext`, `Body`, see `generated-code-contract`); the `Receiver` / `ThisReceiver` / `CallableMethods` / `MethodCandidate` / `CallParameter` / `ResolvedMethod` types; the types that these ones use; and the `Weights` utility. The module SHALL depend only on JDK types plus the relocated `percolate-javapoet` module — the `CodeBlock` of generated code is `io.github.joke.percolate.javapoet.CodeBlock` (see `javapoet-relocation`). It SHALL NOT depend on `com.palantir.javapoet`, `percolate-annotations`, or `percolate-processor`.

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

### Requirement: TypeMirror is an opaque pass-through token

Engine and strategy code SHALL describe a type with a `TypeUse`. The `javax.lang.model.type.TypeMirror` in it is an
**opaque pass-through token**: code MAY write it into generated code, and SHALL NOT invoke a method on it (`getKind`,
`getTypeArguments`, a cast to `DeclaredType`, …). Each other question about it goes to the `ResolveCtx` seam, with the
`TypeUse`. Consequently a unit test's mocked `ResolveCtx` never stubs a method **on** a `TypeMirror`; the mirror is a
never-stubbed opaque token.

This is the default, not an absolute. These narrow exceptions read a type of the compiler directly, with zero
`Types`/`Elements` involvement:

- `TypeUse` itself, for its name and its parts,
- code that only makes a text or a name from a type: the `Labels` of the built-in strategies, `DotRenderer`, and the name of a
  local variable,
- `Wildcards` of the built-in strategies, because a `TypeUse` does not say if the bound of a wildcard is an upper or a lower one, and
- `ValidateSourceParametersStage`, an engine `Stage` that cannot reach a `ResolveCtx`.

The type-boundary packages of `module-boundaries` answer the questions, so this requirement does not apply to them.

A `DirectiveReader` is **not** an exception to this rule but a different role entirely: reading
`javax.lang.model` annotation structure is its whole purpose, it lives outside the engine, and
`module-boundaries` confines that reading to it.

#### Scenario: Engine and strategy code ask the seam, not the mirror
- **WHEN** a strategy or engine stage needs a type fact about a type that it has
- **THEN** it calls a `ResolveCtx` seam method with the `TypeUse`, and never calls a method on the `TypeMirror` or casts it to a `javax.lang.model` subtype
- **UNLESS** it is one of the documented exceptions

#### Scenario: Generated code contains the type
- **WHEN** a strategy writes a cast to its target
- **THEN** it gives the type of the compiler from the `TypeUse` to the code block, and does not examine it

#### Scenario: A mocked ResolveCtx passes mirrors as never-stubbed tokens
- **WHEN** a unit test drives a strategy or stage with a mocked `ResolveCtx`
- **THEN** each `TypeUse` handed in holds a plain token with no stubbed interactions, and the test stubs only seam methods

## REMOVED Requirements

### Requirement: ResolveCtx is the narrow type-query seam

**Reason**: It states that `ResolveCtx` declares `types()` and `elements()`, and that a type is asked and answered as a `TypeMirror`. Both are no longer true.

**Migration**: The parts that stay are in "Each question and answer about a type is a type use", "The seam exposes no service of the compiler", "Only the engine asks the compiler", "A strategy reads a class through its members" and "ResolveCtx belongs to one mapper".
