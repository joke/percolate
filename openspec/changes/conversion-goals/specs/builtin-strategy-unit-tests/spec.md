# Spec Delta

## ADDED Requirements

### Requirement: A strategy spec asserts the rule and not the code

The unit spec of a built-in strategy SHALL assert the label, the weight, the premises, the used options and the requested members of each rule, or the text of the refusal. It SHALL NOT assert generated source text. It SHALL contain a goal that the strategy does not answer, and SHALL separate this case from a refusal.

#### Scenario: A rule for each element
- **WHEN** a spec asks a container strategy for `List<A>` to `List<B>`
- **THEN** it asserts a premise for each element from `A` to `B`

#### Scenario: A goal of a different strategy
- **WHEN** a spec asks a strategy that can refuse for a goal outside its task
- **THEN** it asserts an empty answer and not a refusal

## REMOVED Requirements

### Requirement: Assertion scope is OperationSpec metadata only
**Reason**: A strategy answers with rules.
**Migration**: See "A strategy spec asserts the rule and not the code".

### Requirement: Container strategies assert their child-scope declaration
**Reason**: There are no child scopes.
**Migration**: See "A strategy spec asserts the rule and not the code".

## MODIFIED Requirements

### Requirement: Builtin unit specs are mock-based over the ResolveCtx seam

Every per-strategy **unit** spec directly under `strategies-builtin/src/test/groovy/io/github/joke/percolate/spi/builtins/` (excluding the `e2e/` subpackage) SHALL exercise its strategy against a **Spock-mocked** `io.github.joke.percolate.spi.ResolveCtx`, stubbing the seam questions the strategy asks (`isList`/`isSet`/`isOptional`/`isAssignable`/`isSameType`/`membersOf`/`superclassOf`/`callableMethods`/…) per scenario. No unit spec SHALL construct a `com.sun.source.util.JavacTask`, a `com.google.testing.compile.Compiler`, or any `Types`/`Elements` pair — there SHALL be **no javac** on the unit path. The former javac fixtures `TypeUniverse` and `PrivateTypeUniverse` are both deleted (see the `expansion-test-harness` capability); no unit spec SHALL reintroduce them or any equivalent shared type substrate.

Every `javax.lang.model.type.TypeMirror` and `javax.lang.model.element.Element` a unit spec passes SHALL be an **opaque, never-stubbed token** (a bare `Mock()` or a distinct object identity): the spec SHALL NOT stub a `TypeMirror`/`Element` method to return type-internal behaviour, because the seam — not the mirror — answers every type question.

#### Scenario: No javac substrate in any builtin unit spec
- **WHEN** the imports of every per-strategy unit spec under `…/spi/builtins/` (excluding `e2e/`) are inspected
- **THEN** none imports `com.sun.source.util.JavacTask`, `com.google.testing.compile.Compiler`, `com.google.testing.compile.JavaFileObjects`, or any `io.github.joke.percolate.spi.test` javac fixture (the deleted `TypeUniverse`/`PrivateTypeUniverse`)

#### Scenario: The seam is mocked and its questions are stubbed
- **WHEN** a builtin unit spec exercises its strategy
- **THEN** it holds a `ResolveCtx ctx = Mock()` and stubs the seam questions the scenario needs (e.g. `ctx.isList(type) >> true`)
- **AND** it asserts the returned `Rule` metadata, never invoking `render(...)`

#### Scenario: TypeMirror is an opaque never-stubbed token
- **WHEN** a builtin unit spec passes a `TypeMirror` or `Element` to its strategy
- **THEN** that value is a bare `Mock()` (or a distinct identity) with no stubbed `TypeMirror`/`Element` method
- **AND** the type answers the strategy needs come from the mocked `ResolveCtx`, not from the mirror

### Requirement: Pinning policy for current-behaviour findings

Where a unit spec discovers behaviour that is unintentional or worth questioning but lies outside the scope of the current change to fix, the spec SHALL pin the current behaviour with a feature method whose name signals the pinning intent. Adjacent to the feature method's `then:` block, the spec SHALL place a single-line source comment of the form `// FOLLOW-UP: <one-line summary>` so that the audit trail is discoverable by the next maintainer reading the test.

The `MethodCallBridge.subtypeDistance` finding — that `subtypeDistance` returns `0` for **both** same-type and non-assignable inputs — SHALL be carried forward unchanged, now pinned **mock-only** in `SubtypeDistanceSpec` (against a stubbed `ResolveCtx`) rather than driven through a real type hierarchy in `MethodCallBridgeSpec`. (Findings tied to the retired per-operation container strategies are not carried forward.)

#### Scenario: The subtype-distance finding is pinned mock-only
- **WHEN** `SubtypeDistanceSpec` is inspected
- **THEN** at least one feature method demonstrates that the distance is `0` for both same-type and non-assignable inputs, stubbing those answers on a mocked `ResolveCtx`, and pins the resulting `weight` on the `Rule` built by `MethodCallBridge`
- **AND** a `// FOLLOW-UP:` source comment appears within twenty lines of that feature method

### Requirement: Per-resolver scenario coverage

Each `<ResolverClassSimpleName>Spec.groovy` SHALL cover, at minimum, the scenarios required by the corresponding `Requirement` in the `source-path-resolution` capability — specifically the resolver's positive-match scenarios and rejection scenarios. The spec SHALL exercise the resolver against a **mocked `ResolveCtx`** seam, stubbing the member-reflection questions (`membersOf`, `isMethod`, `isField`, `kind`, `qualifiedName`, …) over opaque member tokens; it SHALL use no javac, `TypeUniverse`, or `ResolveCtxBuilder`.

For `GetterPathResolverSpec`, scenarios SHALL include: a positive match on a JavaBean `getX()` accessor, a positive match on an `isX()` accessor with boolean return, rejection of parameterized overloads, rejection of methods inherited from `java.lang.Object`, and rejection of non-declared parent types. The positive-match assertions SHALL pin `weight` equal to `Weights.STEP_GETTER`.

For `MethodPathResolverSpec`, scenarios SHALL include: a positive match on a canonical record component accessor, a positive match on a non-record fluent-style accessor, rejection of parameterized methods, rejection of methods inherited from `java.lang.Object`, and rejection of non-declared parent types. The positive-match assertions SHALL pin `weight` equal to `Weights.STEP_METHOD`. The spec SHALL NOT gate behaviour on `ElementKind.RECORD`.

For `FieldPathResolverSpec`, scenarios SHALL include: a positive match on a public field, rejection of private fields, and rejection of static fields. The positive-match assertions SHALL pin `weight` equal to `Weights.STEP_FIELD`.

#### Scenario: GetterPathResolverSpec covers JavaBean and boolean accessors
- **WHEN** `GetterPathResolverSpec.groovy` is inspected
- **THEN** the spec contains at least five feature methods covering: `getX` match, `isX` match, parameterized-overload rejection, Object-method rejection, non-declared-parent rejection
- **AND** the positive-match feature methods assert the returned `Read`'s `weight` equals `Weights.STEP_GETTER`
- **AND** the resolver is driven against a mocked `ResolveCtx`, not a real type hierarchy

#### Scenario: MethodPathResolverSpec covers record and non-record parents
- **WHEN** `MethodPathResolverSpec.groovy` is inspected
- **THEN** the spec contains at least five feature methods covering: canonical record accessor match, non-record fluent method match, parameterized-method rejection, Object-method rejection, non-declared-parent rejection
- **AND** the positive-match feature methods assert the returned `Read`'s `weight` equals `Weights.STEP_METHOD`

#### Scenario: FieldPathResolverSpec covers visibility and modifiers
- **WHEN** `FieldPathResolverSpec.groovy` is inspected
- **THEN** the spec contains at least three feature methods covering: public-field match, private-field rejection, static-field rejection
- **AND** the positive-match feature method asserts the returned `Read`'s `weight` equals `Weights.STEP_FIELD`

### Requirement: Conversion strategy unit spec presence and coverage

The two `type-conversion` built-ins SHALL each have a corresponding Spock specification following the established per-strategy pattern: `PrimitiveWrapperConversionSpec.groovy` and `WidenPrimitiveSpec.groovy`, each residing at `strategies-builtin/src/test/groovy/io/github/joke/percolate/spi/builtins/<SimpleName>Spec.groovy`, extending `spock.lang.Specification`, carrying `@spock.lang.Tag('unit')`, exercising its strategy against a **mocked `ResolveCtx`** seam (stubbing `isPrimitive`/`boxed`/`unboxed`/`kind`/`asTypeElement`/… as the scenario needs) over opaque `TypeMirror` tokens, with no javac substrate.

Assertions SHALL be metadata-only per the *Assertion scope is rule metadata only* requirement — specs SHALL assert on the emitted `Rule`'s premise type(s), premise kind and weight, and on the presence/emptiness of the returned `Stream`. Specs SHALL NOT invoke codegen `render(...)` or pin `CodeBlock` output.

`PrimitiveWrapperConversionSpec` SHALL cover at minimum: a boxing happy path (target `Integer` ⇒ one `Rule`, premise `int`, weight `Weights.STEP`), an unboxing happy path (target `int` ⇒ premise `Integer`), and an empty-return precondition (target neither a wrapper nor a primitive with a wrapper).

`WidenPrimitiveSpec` SHALL cover at minimum: a widening happy path asserting the narrower-source rules emitted for a numeric target (e.g. target `long` ⇒ one `Rule` per `byte`, `short`, `char`, `int`, each with weight `Weights.STEP`), an IEEE precision-losing leg (e.g. a rule consuming `long` to produce `double` exists), a `boolean`-target empty-return, and a narrowing empty-return (no rule consuming `long` to produce `int`).

#### Scenario: conversion strategy specs are present and tagged
- **WHEN** `strategies-builtin/src/test/groovy/io/github/joke/percolate/spi/builtins/` is inspected
- **THEN** `PrimitiveWrapperConversionSpec.groovy` and `WidenPrimitiveSpec.groovy` are both present
- **AND** each extends `spock.lang.Specification` and carries `@spock.lang.Tag('unit')`

#### Scenario: PrimitiveWrapperConversionSpec covers boxing, unboxing, and a precondition
- **WHEN** `PrimitiveWrapperConversionSpec.groovy` is inspected
- **THEN** a feature method asserts that a wrapper target emits one `Rule` with the matching primitive premise type and `Weights.STEP`
- **AND** a feature method asserts the unboxing direction (primitive target ⇒ wrapper premise)
- **AND** a feature method asserts an empty `Stream` for a target that is neither a wrapper nor a primitive with a wrapper

#### Scenario: WidenPrimitiveSpec covers widening, an IEEE leg, and rejections
- **WHEN** `WidenPrimitiveSpec.groovy` is inspected
- **THEN** a feature method asserts the narrower-source `Rule`s emitted for a numeric target with weight pinned
- **AND** a feature method asserts a precision-losing IEEE leg is emitted (e.g. `long → double`)
- **AND** a feature method asserts an empty `Stream` for a `boolean` target
- **AND** a feature method asserts no spec is emitted for a narrowing conversion (e.g. `long → int`)

### Requirement: Builder strategy unit specs cover discovery, the subset gate, and pricing

Each builder strategy's unit specification SHALL cover, at minimum, its positive discovery scenario, its rejection scenarios, the containment gate, and its self-pricing, exercised against a **mocked `ResolveCtx`** seam with no javac and no `ResolveCtxBuilder`.

The required scenarios per builder strategy are: a target matching its convention yields one `Rule` with one member premise per declared child; a target whose entry point, builder type, or `build()` method is private or absent yields no rule; a declared child with no matching setter yields no rule; a declared-children set that is a strict subset of the available setters still yields a rule carrying only the declared premises; an empty declared-children set yields no rule; and the emitted weight follows the builder form's rank under the `construction.preference` option — `Weights.STEP` when the option ranks the builder form first, and the weight of its rank otherwise.

#### Scenario: A builder spec asserts the containment gate both ways
- **WHEN** `FluentBuilderSpec` is inspected
- **THEN** it contains a feature asserting an offer when the declared children are a strict subset of the setters
- **AND** a feature asserting no offer when a declared child has no matching setter

#### Scenario: A builder spec asserts the empty-declaration bail
- **WHEN** any builder strategy spec is inspected
- **THEN** it contains a feature asserting that an empty declared-children set yields no offer

#### Scenario: A builder spec asserts its self-pricing under several preferences
- **WHEN** any builder strategy spec is inspected
- **THEN** it contains features asserting the emitted weight under a `construction.preference` value ranking the builder form first and under one ranking it lower
- **AND** the option value is supplied by stubbing the mocked seam's `option(String)` lookup

#### Scenario: Builder specs use the mocked seam only
- **WHEN** the four builder strategy specs are inspected
- **THEN** each stubs `ResolveCtx` as a mock and constructs no `Types`/`Elements` pair

### Requirement: SetterAssembly's unit spec covers its gate, its member request, and its rank pricing

`SetterAssemblySpec` SHALL cover, at minimum, the strategy's positive discovery scenario, every rejection branch of its gate, its member request, and its self-pricing, exercised against a **mocked `ResolveCtx`** seam with no javac and no `ResolveCtxBuilder`.

The required scenarios are: a bean with a no-argument constructor and matching setters yields one `Rule` with one member premise per declared child; a missing, private, or parameterised-only constructor yields no rule; an abstract target yields no rule; a declared child with no matching setter yields no rule; a declared-children set that is a strict subset of the available setters still yields a rule carrying only the declared premises; an empty declared-children set yields no rule; an inherited setter matches; a `this`-returning setter matches; the emitted rule declares one `MemberRequest.method` whose dedup key distinguishes the setter form; and the emitted weight follows the strategy's rank under at least three option values.

#### Scenario: The spec asserts the containment gate both ways
- **WHEN** `SetterAssemblySpec` is inspected
- **THEN** it contains a feature asserting an offer when the declared children are a strict subset of the setters
- **AND** a feature asserting no offer when a declared child has no matching setter

#### Scenario: The spec asserts every constructor rejection branch
- **WHEN** `SetterAssemblySpec` is inspected
- **THEN** it contains features asserting no offer for an absent no-argument constructor, for a private one, and for an abstract target

#### Scenario: The spec asserts the empty-declaration bail
- **WHEN** `SetterAssemblySpec` is inspected
- **THEN** it contains a feature asserting that an empty declared-children set yields no offer

#### Scenario: The spec asserts the setter match rules
- **WHEN** `SetterAssemblySpec` is inspected
- **THEN** it contains a feature asserting that an inherited setter matches
- **AND** a feature asserting that a `this`-returning setter matches

#### Scenario: The spec asserts the member request
- **WHEN** `SetterAssemblySpec` is inspected
- **THEN** it contains a feature asserting that the emitted spec declares exactly one `MemberRequest.method`
- **AND** a feature asserting that the dedup key distinguishes the setter form, the target, and the ordered children

#### Scenario: The spec asserts its rank pricing
- **WHEN** `SetterAssemblySpec` is inspected
- **THEN** it contains features asserting the emitted weight for an unset option, for a value ranking the setter form first, and for a value ranking it last
- **AND** the option value is supplied by stubbing the mocked seam's `option(String)` lookup

#### Scenario: The spec uses the mocked seam only
- **WHEN** `SetterAssemblySpec` is inspected
- **THEN** it stubs `ResolveCtx` as a mock and constructs no `Types`/`Elements` pair
