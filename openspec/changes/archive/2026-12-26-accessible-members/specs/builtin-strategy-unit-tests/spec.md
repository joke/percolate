# Spec Delta

## MODIFIED Requirements

### Requirement: Builtin unit specs are mock-based over the ResolveCtx seam

Every per-strategy **unit** spec directly under `strategies-builtin/src/test/groovy/io/github/joke/percolate/spi/builtins/` (excluding the `e2e/` subpackage) SHALL exercise its strategy against a **Spock-mocked** `io.github.joke.percolate.spi.ResolveCtx`, stubbing the seam questions the strategy asks (`isList`/`isSet`/`isOptional`/`isAssignable`/`isSameType`/`members`/`everyMember`/`callableMethods`/…) per scenario. No unit spec SHALL construct a `com.sun.source.util.JavacTask`, a `com.google.testing.compile.Compiler`, or any `Types`/`Elements` pair — there SHALL be **no javac** on the unit path. The former javac fixtures `TypeUniverse` and `PrivateTypeUniverse` are both deleted (see the `expansion-test-harness` capability); no unit spec SHALL reintroduce them or any equivalent shared type substrate.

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

### Requirement: Per-resolver scenario coverage

Each `<ResolverClassSimpleName>Spec.groovy` SHALL cover, at minimum, the scenarios required by the corresponding `Requirement` in the `source-path-resolution` capability — specifically the resolver's positive-match scenarios and rejection scenarios. The spec SHALL exercise the resolver against a **mocked `ResolveCtx`** seam, stubbing the member-reflection questions (`members`, `kind`, `qualifiedName`, …) with plain `Member` values; it SHALL use no javac, `TypeUniverse`, or `ResolveCtxBuilder`.

For `GetterPathResolverSpec`, scenarios SHALL include: a positive match on a JavaBean `getX()` accessor, a positive match on an `isX()` accessor with boolean return, and rejection of parameterized overloads. The positive-match assertions SHALL pin `weight` equal to `Weights.STEP_GETTER`.

For `MethodPathResolverSpec`, scenarios SHALL include: a positive match on a canonical record component accessor, a positive match on a non-record fluent-style accessor, and rejection of parameterized methods. The positive-match assertions SHALL pin `weight` equal to `Weights.STEP_METHOD`. The spec SHALL NOT gate behaviour on `ElementKind.RECORD`.

For `FieldPathResolverSpec`, scenarios SHALL include: a positive match on a field and rejection of static fields. Which members the query gives (none that is private or of `java.lang.Object`, and none for a type that is not declared) is a matter of the query, and the compile tests of `member-access` SHALL cover it. The positive-match assertions SHALL pin `weight` equal to `Weights.STEP_FIELD`.

#### Scenario: GetterPathResolverSpec covers JavaBean and boolean accessors
- **WHEN** `GetterPathResolverSpec.groovy` is inspected
- **THEN** the spec contains feature methods covering: `getX` match, `isX` match, parameterized-overload rejection
- **AND** the positive-match feature methods assert the returned `Read`'s `weight` equals `Weights.STEP_GETTER`
- **AND** the resolver is driven against a mocked `ResolveCtx`, not a real type hierarchy

#### Scenario: MethodPathResolverSpec covers record and non-record parents
- **WHEN** `MethodPathResolverSpec.groovy` is inspected
- **THEN** the spec contains feature methods covering: canonical record accessor match, non-record fluent method match, parameterized-method rejection
- **AND** the positive-match feature methods assert the returned `Read`'s `weight` equals `Weights.STEP_METHOD`

#### Scenario: FieldPathResolverSpec covers visibility and modifiers
- **WHEN** `FieldPathResolverSpec.groovy` is inspected
- **THEN** the spec contains feature methods covering: field match and static-field rejection
- **AND** the positive-match feature method asserts the returned `Read`'s `weight` equals `Weights.STEP_FIELD`

## ADDED Requirements

### Requirement: The logic of a strategy is individually testable

A built-in strategy that fuses a sub-algorithm or a matching decision into one method SHALL have that logic in methods, or in package-private collaborators, that are individually unit-testable over the mocked `ResolveCtx` seam, for example the name matching of the accessors. Each extracted collaborator SHALL have its own `@Tag('unit')` mock-based spec. No method of a strategy SHALL be `private`.

#### Scenario: A matching predicate is isolable
- **WHEN** the getter or boolean-`is` matching of `GetterPathResolver` is unit-tested
- **THEN** it is asserted with `Member` values of the query, without a real type hierarchy

### Requirement: Questionable behaviour is pinned with a follow-up comment

Where a unit spec discovers behaviour that is unintentional or worth questioning but lies outside the scope of the current change to fix, the spec SHALL pin the current behaviour with a feature method whose name signals the pinning intent. Adjacent to the feature method's `then:` block, the spec SHALL place a single-line source comment of the form `// FOLLOW-UP: <one-line summary>` so that the audit trail is discoverable by the next maintainer reading the test.

#### Scenario: A finding is pinned
- **WHEN** a unit spec pins behaviour that is worth questioning
- **THEN** a `// FOLLOW-UP:` source comment appears within twenty lines of that feature method

## REMOVED Requirements

### Requirement: Builtin strategies with hidden logic are decomposed into individually testable units

**Reason**: It names the collaborator `SubtypeDistance` and the query `superclassOf`, which do not exist.

**Migration**: See "The logic of a strategy is individually testable".

### Requirement: Pinning policy for current-behaviour findings

**Reason**: Its only finding is that of `SubtypeDistance`, which does not exist.

**Migration**: See "Questionable behaviour is pinned with a follow-up comment".
