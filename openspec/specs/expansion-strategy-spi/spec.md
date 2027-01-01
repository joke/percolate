# Expansion Strategy SPI Spec

## Purpose

This spec defines the strategy author surface for the expansion engine: immutable result types, one interface for each role (`Conversion`, `Construction`, `Accessor`, `Sequence`, `Presence`, `TextForm`, `DirectiveReader` and `RuleStrategy`), built-in strategies, and registration of all roles for the one service `Extension` with ServiceLoader and AutoService.

## Requirements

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

### Requirement: The order of the strategies has no effect on the plan

The list of each role SHALL be sorted by the ascending class name, so that the output is repeatable. The order SHALL NOT have an effect on the selected plan, and no kind of strategy SHALL run before a different kind.

#### Scenario: Provided strategy list is one sorted list
- **WHEN** Dagger provides the list of a role for a round
- **THEN** the list contains every registered extension of the role, sorted by ascending `getClass().getName()`

#### Scenario: A reversed list gives the same code
- **WHEN** a mapper is compiled with each list in the opposite order
- **THEN** the generated code is identical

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

### Requirement: Directive keys are declared by their owning strategy

Each strategy that reads a directive input SHALL declare the key it reads as its own constant, in the module
that owns the input's meaning. A key SHALL NOT be declared in the `processor` module, in `Directive`, or in any
core stage.

#### Scenario: A key constant lives with its reader
- **WHEN** the constant for the `format` key is located
- **THEN** it is declared in the temporal strategy that reads it, not in a core class

#### Scenario: A third-party key needs no registration
- **WHEN** a third-party strategy reads an input keyed by a name only it knows
- **THEN** no core registration, enum constant, or spec change is required for that key to travel with the demand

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

### Requirement: A type and its nullness are one value

The SPI SHALL have one immutable value for the use of a type. It SHALL contain the type of the compiler, its nullness, and the same value for each type argument, array component and bound of a wildcard. Goals, premises, rules and reads SHALL use this value. No part of the SPI SHALL give a type and its nullness as two values.

#### Scenario: The parts of a type
- **WHEN** a strategy examines the target `List<@Nullable String>` of a null-marked class
- **THEN** the value gives `NON_NULL` for the list and `NULLABLE` for its argument

#### Scenario: Two equal types
- **WHEN** two values have the same type and the same nullness in each part, but one has an annotation and the other one only the mark of its class
- **THEN** the two values are equal

### Requirement: A strategy reads a type at its declaration

The type-query seam SHALL read the nullness of each part of a type, from the type and the element that declares it. A demand SHALL NOT answer questions about nullness, and a strategy SHALL NOT read an annotation to find it.

#### Scenario: A constructor parameter
- **WHEN** a strategy reads the type of a constructor parameter `List<@Nullable B>` of a null-marked class
- **THEN** the element of the result is `NULLABLE`

#### Scenario: A type that a strategy builds
- **WHEN** a strategy makes a `Stream` of the element of the demanded type
- **THEN** the element of the `Stream` has the nullness of the demanded element

### Requirement: The seam answers if a value fits

The type-query seam SHALL answer if one type use fits another one, and SHALL describe a type use as one of its supertypes, with the nullness of each type argument. A strategy SHALL be able to ask both questions without a compiler type.

#### Scenario: A subtype with a nullable element
- **WHEN** a strategy asks for `ArrayList<@Nullable A>` as a `List`
- **THEN** the answer is `List<@Nullable A>`

#### Scenario: A type that is no subtype
- **WHEN** a strategy asks for `Set<A>` as a `List`
- **THEN** there is no answer

### Requirement: A strategy answers only its question

A strategy SHALL decide only from the question of its role and the type seam: a conversion and a strategy for rules from a goal, a form of construction from a type, and an accessor from a type and one segment. It SHALL NOT see other goals, other strategies or the graph.

#### Scenario: A conversion
- **WHEN** a strategy converts a `String` to a `UUID`
- **THEN** it answers a goal with the target `UUID` and names `String` as the type that it needs

#### Scenario: An element type
- **WHEN** a strategy maps the elements of its own container type
- **THEN** it reads the element type from the source of the goal and writes no type variable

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

### Requirement: A strategy reads one step of a source path

The answer for a segment SHALL contain the type of the value, its nullness, a weight and the code for the access. It SHALL also contain the member that the code reads, or state that it reads none. An accessor SHALL describe only the read of a present object. For an object that can be absent, percolate SHALL read the segment only if the object is present, and the value SHALL be nullable (see `source-path-resolution`).

#### Scenario: An own accessor
- **WHEN** a strategy reads the segment `x` of a `Node` with `node.get("x")`
- **THEN** a path through a `Node` works at each depth, also after a nullable step, and the strategy contains no code for an absent `Node`

#### Scenario: A read of a member
- **WHEN** an accessor gives a read for the method `fetchName()` and states no other result
- **THEN** the result is the type of the method for this parent, and an error about the read stands at the method

#### Scenario: A forgotten member
- **WHEN** an author writes a read and names neither a member nor that it has none
- **THEN** the code of the accessor does not compile

### Requirement: The strategy is a part of the identity of a rule

Two rules of different strategies SHALL be different, also with the same label, types and weight. An error about a strategy SHALL name its class.

#### Scenario: Two strategies for one container
- **WHEN** a third-party strategy collects a `List` with the same label and weight as the built-in one
- **THEN** the compilation fails with an ambiguity that names both classes, independent of their names

### Requirement: A weight is not negative

A rule or a step with a negative weight SHALL be a compile error that names the strategy.

#### Scenario: A negative weight
- **WHEN** a strategy offers a rule with the weight `-1`
- **THEN** the compilation fails, and the error names the class of the strategy

### Requirement: A rule states the options that it used

A rule SHALL state each option of the binding that has an effect on its code. An option that no rule of the plan states SHALL be reported as unused.

#### Scenario: A format
- **WHEN** a rule for a `String` reads the option `format`
- **THEN** the rule states it, and the option is not reported

### Requirement: A rule can request a member of the generated class

A rule SHALL be able to request a constant, a field or a helper method. Equal requests of one mapper SHALL give one member. The engine SHALL select a free name and give a reference to the code of the rule.

#### Scenario: Two equal formatters
- **WHEN** two properties need the same formatter
- **THEN** the generated class contains one constant for it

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

### Requirement: A rule states its kind

A rule SHALL state what it does with the value: use, copy, call, map a present value, map each element, wrap, convert, build, or select by the subtype. The engine SHALL order the kinds. A strategy SHALL NOT be able to change this order with a weight.

#### Scenario: A cheap rule of a later case
- **WHEN** a strategy offers to wrap a sequence with the weight 0, and the sequence can be mapped by element
- **THEN** the elements are mapped

### Requirement: A weight counts the steps of a conversion

A weight SHALL compare only conversions of plain values and accessors. `Weights.STEP` SHALL be one step. A strategy MAY add `Weights.TIE_BREAK` to the worse one of two equal conversions.

#### Scenario: Two direct conversions
- **WHEN** two strategies convert `Instant` to `String` in one step, and one of them adds the tie-break
- **THEN** the other one is selected without an ambiguity

### Requirement: A strategy states the form of a type

A form of construction SHALL answer how a type is built with a `Shape`: the order of its form, its properties with their names, types, whether each is required and whether a complete mapping demands it, and the rule for the properties that are supplied. A shape SHALL NOT depend on the declarations of a mapper. A `Goal` SHALL NOT tell a strategy which parts of the target an author declared.

A strategy that reads segments of a source path SHALL be able to list the segments of a type, for the text of an error.

#### Scenario: A form of a third party
- **WHEN** a strategy of a third party gives a shape with an order below that of each built-in form
- **THEN** its form builds the type, without a change of the processor

#### Scenario: Two forms of the same order
- **WHEN** two strategies give a shape of the same lowest order for one type
- **THEN** the compilation fails, and the error names both strategies

### Requirement: A goal names its declared branches

A goal SHALL tell a strategy which branches the author declared for it, apart from its options. A rule SHALL state each branch that it uses. A branch that no rule of the plan states SHALL be reported as a declaration without an effect. The engine SHALL NOT read the content of a branch.

#### Scenario: A goal with a named method
- **WHEN** the return value of a method has a named method and branches
- **THEN** its goal has the branches, and has no options

#### Scenario: No strategy reads branches
- **WHEN** no strategy on the processor path answers a goal with branches
- **THEN** the compilation fails, and does not ignore the branches

### Requirement: The seam answers which subtypes a sealed type permits

`ResolveCtx` SHALL answer which subtypes a type permits. The answer SHALL be empty for a type that is not sealed, and for a compiler that does not know sealed types. The artifacts SHALL stay usable with a JDK 11.

#### Scenario: A sealed interface
- **WHEN** a strategy asks for a sealed interface that is compiled with Java 17 or later
- **THEN** it gets each permitted subtype in the order of the declaration

#### Scenario: A sealed type without a permits clause
- **WHEN** the subtypes of a sealed interface stand in the same file, and the interface has no `permits`
- **THEN** the strategy gets the same answer

#### Scenario: A JDK without sealed types
- **WHEN** the processor runs with a JDK 11
- **THEN** the answer is empty, and there is no error

### Requirement: The seam gives the text forms

`ResolveCtx` SHALL give the one form for the text of a type, or none. If more than one form is for the type, percolate SHALL refuse the mapping itself, and the strategy SHALL NOT see the forms. A strategy of a third party SHALL be able to get the literal of a type through it. The processor SHALL load the forms one time through the `ServiceLoader`, in a fixed order.

#### Scenario: A strategy with a literal of its own
- **WHEN** a strategy of a third party reads the text of its own annotation for an `int` target
- **THEN** it gets the literal from the form for `int`, without a class of the built-in strategies

#### Scenario: A type without a form
- **WHEN** a strategy asks for the form of a type that has none
- **THEN** it gets an empty answer

#### Scenario: Two forms
- **WHEN** a strategy of a third party asks for the form of a type that has two
- **THEN** percolate names both forms in its error, and the strategy contains no code for it

### Requirement: The built-in forms are registered

The service registration spec of `strategies-builtin` SHALL assert that the `ServiceLoader` discovers the built-in forms: for `String`, the primitives and their wrappers, `BigInteger`, `BigDecimal`, enums, `UUID`, `URI` and `Locale`.

#### Scenario: All built-in forms
- **WHEN** the registration spec loads the forms
- **THEN** it finds exactly one form for each of these types

### Requirement: A strategy can offer a conversion as the last resort

The SPI SHALL have a weight for a conversion that is used only if no route through methods of the author exists. It SHALL be higher than the weight of each usual chain. The built-in conversions of texts, and of numbers to `BigInteger` and `BigDecimal`, SHALL use it.

#### Scenario: A chain of methods
- **WHEN** a chain of three methods and one unboxing gives the target, and a strategy offers one conversion as the last resort
- **THEN** the chain is selected

### Requirement: The use of a type says if it can be changed

The value for the use of a type SHALL say for the type and for each part of it if it is modifiable, unmodifiable or an unmodifiable view. The equality of two uses SHALL ignore this. A strategy SHALL NOT read an annotation to find it.

#### Scenario: A marked type
- **WHEN** a strategy examines the target `@Unmodifiable List<A>`
- **THEN** the value says that the list is unmodifiable

#### Scenario: Equality
- **WHEN** two uses differ only in a mark
- **THEN** they are equal, and one fits the other

#### Scenario: A supertype
- **WHEN** a strategy asks for a marked `ArrayList<A>` as a `List`
- **THEN** the result has the same mark

### Requirement: A goal says that its arguments are named

A goal with a named method SHALL say if the method gets the parameters of the mapper method by name, because the author declared no source. The answer SHALL be no by default.

#### Scenario: No source
- **WHEN** the author declares `using` without a `source`
- **THEN** the goal has the name of the method and no source, and says that the arguments are named

#### Scenario: A source with a default
- **WHEN** the author declares `using`, a `source` and a `defaultValue`
- **THEN** the goal does not say that the arguments are named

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

### Requirement: Percolate describes the parameters of a method

For each method that can be called, percolate SHALL give a strategy the parameters in the order of their declaration: the name, the type with its nullness, and the name of the inherited value that the parameter takes, if a reader declared one. A strategy SHALL NOT need to read an annotation of a parameter.

#### Scenario: A method with an ambient parameter
- **WHEN** a strategy gets the method `Price price(Integer factor, @Ambient("o") Order order)`
- **THEN** the parameter `factor` has no name of an inherited value, and `order` has `o`

#### Scenario: A method of a used type
- **WHEN** the method belongs to a type in `uses`
- **THEN** the strategy gets the same description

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

A strategy SHALL read the constructors, methods, fields and enum constants of a class only through `members` and `everyMember` (see `member-access`). Each `Member` SHALL have the types of its use and the type variables that it declares itself. A strategy SHALL use the declaration that it holds only for the position of an error. The engine also compares it, to find which member a read states.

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
