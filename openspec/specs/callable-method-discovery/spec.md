# Callable Method Discovery Spec

## Purpose

This spec defines the callable method discovery stage that walks the `@Mapper` interface's full method linearisation and produces an index of the methods that percolate can call: by the type of their result for a conversion, and by their name for a binding with `@Map(using)`.

## Requirements

### Requirement: DiscoverCallableMethodsStage exists and runs after MapperShape discovery

The processor SHALL define a stage `DiscoverCallableMethodsStage` in package `io.github.joke.percolate.processor.internal.stages.discover` that consumes the discovered `@Mapper` `TypeElement` (already available via `MapperContext.getMapperType()`) and produces a `CallableMethods` instance, attached to the per-mapper context.

`DiscoverCallableMethodsStage` SHALL run before `ExpandStage` so the `CallableMethods` index is available to expansion phases via `ResolveCtx`. The stage SHALL be `@Inject`-constructed via Lombok `@RequiredArgsConstructor(onConstructor_ = @Inject)`.

`DiscoverCallableMethodsStage` SHALL NOT expand any goal (no goal exists yet at this stage's runtime).

#### Scenario: Stage is wired into the pipeline before ExpandStage
- **WHEN** the pipeline's stage list is inspected
- **THEN** `DiscoverCallableMethodsStage` appears before `ExpandStage` and after the mapper-shape discovery stages
- **AND** the stage is `@Inject`-constructed via Lombok

#### Scenario: Stage produces a CallableMethods instance attached to MapperContext
- **WHEN** `DiscoverCallableMethodsStage.run(ctx)` completes
- **THEN** the produced `CallableMethods` instance is reachable from `ctx` (and therefore from any `ResolveCtx` derived from it)

### Requirement: Discovery walks the @Mapper interface's full linearisation

`DiscoverCallableMethodsStage` SHALL invoke `ctx.getElements().getAllMembers(mapperType)` to obtain the complete linearisation of methods on the `@Mapper`-annotated `TypeElement`, including those inherited from super-interfaces.

The stage SHALL NOT walk methods declared on any other types — including types that appear as method parameters, return types, or fields of the mapper. Discovery is strictly scoped to the current `@Mapper` interface, its inherited methods, and the types that the mapper declares in `uses` (see the `used-mappers` capability).

#### Scenario: Locally declared methods are discovered
- **WHEN** the `@Mapper` interface declares `Human map(Person p)` directly
- **THEN** the produced index contains a `MethodCandidate` whose `method()` is the `ExecutableElement` for `map(Person)`

#### Scenario: Methods inherited from super-interfaces are discovered
- **WHEN** `@Mapper interface DogMapper extends BaseMapper` and `BaseMapper` declares `Pet adopt(Dog d)`
- **THEN** the produced index contains a `MethodCandidate` whose `method()` is the inherited `adopt(Dog)`

#### Scenario: Methods on parameter or return types are NOT discovered
- **WHEN** the mapper declares `Human map(Person p)` and `Person` itself declares `String getLastName()`
- **THEN** the produced index does NOT contain a `MethodCandidate` for `Person.getLastName()`

#### Scenario: Methods on a used type are discovered
- **WHEN** the mapper declares `uses = CustomerMapper.class` and `CustomerMapper` declares `CustomerView map(Customer c)`
- **THEN** the produced index contains a `MethodCandidate` for that method

### Requirement: Object-inherited members are filtered

`DiscoverCallableMethodsStage` SHALL exclude any method whose enclosing element is `java.lang.Object` (i.e. `toString`, `hashCode`, `equals`, `getClass`, `clone`, `wait`, `wait(long)`, `wait(long, int)`, `notify`, `notifyAll`, `finalize`).

#### Scenario: toString from Object is excluded
- **WHEN** discovery walks an `@Mapper` interface that does not override `toString`
- **THEN** no `MethodCandidate` is produced for `toString()`

#### Scenario: User-declared toString on the @Mapper IS discovered
- **WHEN** an `@Mapper` interface explicitly declares its own `String toString()` method
- **THEN** a `MethodCandidate` is produced for that method (the filter applies by enclosing type, not by name)

### Requirement: Multi-parameter methods are filtered

`DiscoverCallableMethodsStage` SHALL keep only methods whose **non-ambient** declared-parameter count is
**exactly one**: a method qualifies iff `getParameters().size() - <count of parameters annotated @Ambient> == 1`.
Any method with zero non-ambient parameters, or with more than one, SHALL be excluded. `@Ambient` parameters
SHALL NOT participate in this decision — they are sourced by name from an enclosing scope's named inputs
rather than from the mapped value, so a method carrying them is still structurally a one-input bridge (`MethodCallBridge` consumes
only single-mapped-parameter candidates; see `ambient-parameters` and expansion-strategy-spi).

The former deferral of multi-parameter methods to a future multi-argument assembly strategy (an
`AssemblyStrategy` analogous to `ConstructorCall` but over a callable method) is **withdrawn**. That approach
is explicitly rejected: nested-target assembly through `ConstructorCall` plus single-argument delegation
already express multi-argument construction from mapped sources, and the remaining need — threading a value
that is not derived from the mapped object — is served by `@Ambient` without a new assembly strategy.

#### Scenario: Two-parameter method with no ambient is excluded
- **WHEN** the mapper declares `Pet adopt(Dog d, Owner o)`
- **THEN** the produced index does NOT contain a `MethodCandidate` for `adopt(Dog, Owner)`

#### Scenario: Single-parameter method is included
- **WHEN** the mapper declares `Pet adopt(Dog d)`
- **THEN** the produced index contains a `MethodCandidate` for `adopt(Dog)`

#### Scenario: Zero-parameter method is excluded
- **WHEN** the mapper declares `Pet stray()`
- **THEN** the produced index does NOT contain a `MethodCandidate` for `stray()` (its non-ambient parameter count is not exactly one)

#### Scenario: Two-parameter method with one ambient is included
- **WHEN** the mapper declares `default Price mapPrice(Integer taxFactor, @Ambient Order order)`
- **THEN** the produced index contains a `MethodCandidate` for it, because its non-ambient parameter count is exactly one

#### Scenario: Several ambients still leave one mapped parameter
- **WHEN** the mapper declares `default Price mapPrice(Integer taxFactor, @Ambient Order order, @Ambient Locale locale)`
- **THEN** the produced index contains a `MethodCandidate` for it

#### Scenario: An all-ambient method is excluded
- **WHEN** the mapper declares `default Price mapPrice(@Ambient Order order)`
- **THEN** the produced index does NOT contain a `MethodCandidate` for it, because its non-ambient parameter count is zero

#### Scenario: Two mapped parameters plus an ambient is excluded
- **WHEN** the mapper declares `default Price mapPrice(Integer taxFactor, Integer discount, @Ambient Order order)`
- **THEN** the produced index does NOT contain a `MethodCandidate` for it, because its non-ambient parameter count is two

### Requirement: CallableMethods exposes producing(TypeMirror) only

The `CallableMethods` interface SHALL expose a single query method:

```java
public interface CallableMethods {
    Stream<MethodCandidate> producing(TypeMirror outputType);
}
```

`producing(outputType)` SHALL return every `MethodCandidate` whose method's resolved return type is assignable to `outputType` (covariant return). Strategies SHALL receive an empty stream if no candidate matches.

`CallableMethods` SHALL NOT expose any other query methods, mutation methods, or accessors. A `forward-walk` query (e.g. `accepting(inputType)`) is deliberately deferred — no v1 strategy needs it.

#### Scenario: producing returns a candidate whose return type is the queried type
- **WHEN** `callableMethods.producing(<Pet>)` is invoked and the index contains `Pet adopt(Dog d)`
- **THEN** the returned stream contains the corresponding `MethodCandidate`

#### Scenario: producing matches covariantly
- **WHEN** `callableMethods.producing(<Animal>)` is invoked and the index contains `Pet adopt(Dog d)` (where `Pet` is assignable to `Animal`)
- **THEN** the returned stream contains the `MethodCandidate` for `adopt(Dog)`

#### Scenario: producing returns empty when no candidate matches
- **WHEN** `callableMethods.producing(<UnrelatedType>)` is invoked and no candidate's return type is assignable to `UnrelatedType`
- **THEN** the returned stream is empty

#### Scenario: CallableMethods has no other public methods
- **WHEN** the source of the `CallableMethods` interface is inspected
- **THEN** the interface declares exactly one method (`producing`) and no default methods

#### Scenario: producing resolves an inherited generic return type
- **WHEN** the mapper inherits `T conv(S source)` from `Base<Customer, CustomerView>` and `callableMethods.producing(<CustomerView>)` is invoked
- **THEN** the returned stream contains the `MethodCandidate` for `conv`, with the parameter type `Customer`

### Requirement: MethodCandidate carries method and receiver

`MethodCandidate` SHALL be an immutable Lombok `@Value` type with two fields:

- `ResolvedMethod method` — the method, with its parameter types, return type and exception types resolved against the type that contains it. It also exposes the `ExecutableElement` for names, annotations and modifiers.
- `Receiver receiver` — an abstraction over the call expression's receiver (e.g. `this`).

`MethodCandidate` SHALL NOT carry pre-computed weights; consumers compute weight from the candidate's method and the bridge query.

#### Scenario: MethodCandidate exposes both fields
- **WHEN** a `MethodCandidate` is constructed with a method and receiver
- **THEN** `getMethod()` and `getReceiver()` return those values

#### Scenario: MethodCandidate is value-equal
- **WHEN** two `MethodCandidate` instances are constructed with equal method and receiver
- **THEN** they are `equal` and have equal `hashCode`s

#### Scenario: One inherited method in two containers gives two candidates
- **WHEN** two types inherit the same method from a generic base type with different type arguments
- **THEN** the candidate of each type carries the types that result from its own type arguments

### Requirement: Receiver abstraction with ThisReceiver as the v1 implementor

The `percolate-spi` module SHALL define an interface `Receiver`:

```java
public interface Receiver {
    CodeBlock asExpression();
}
```

`asExpression()` SHALL return an `io.github.joke.percolate.javapoet.CodeBlock` (the relocated JavaPoet type) that renders the receiver's call-expression form (e.g. `this`, or `this.fieldName` for a used type).

Two implementations SHALL exist: `ThisReceiver` for the methods of the mapper itself, and a field receiver for the methods of a used type. `ThisReceiver.asExpression()` SHALL return `CodeBlock.of("this")`. `ThisReceiver` is a singleton or stateless instance; the discovery stage attaches it to every `MethodCandidate` of the mapper itself.

#### Scenario: ThisReceiver renders the literal token "this"
- **WHEN** `ThisReceiver.INSTANCE.asExpression()` is invoked
- **THEN** the returned `CodeBlock` renders to the literal string `this`

#### Scenario: All v1 candidates carry ThisReceiver
- **WHEN** `DiscoverCallableMethodsStage` produces an index and a `MethodCandidate` for a method of the mapper itself is inspected
- **THEN** the candidate's `receiver()` is the `ThisReceiver` instance

#### Scenario: Candidates of a used type carry a field receiver
- **WHEN** the index contains a `MethodCandidate` for a method of the used type `CustomerMapper`
- **THEN** its receiver renders `this.customerMapper`

### Requirement: MethodCandidate is the nullability source for callable methods

`MethodCandidate.method` SHALL be the authoritative source for callable-method nullability derivation. When `MethodCallBridge` produces a callable-method `Rule`, it SHALL state the result's `Nullability` via the type-query seam, from the resolved return type, the declared return type and the method as the scope, including the nullness of each type argument (see the `nullability` capability). No nullness field is added to `MethodCandidate`.

Parameter nullability of the callable's input is similarly derived on demand from the resolved type and the declaration of the parameter when the bridge types the rule's premise.

The `DiscoverCallableMethodsStage` stage SHALL NOT precompute, cache, or attach any `Nullability` data to the candidate index. Nullability resolution is deferred to spec-production time.

#### Scenario: MethodCandidate exposes ExecutableElement unchanged
- **WHEN** the source of `MethodCandidate` is inspected
- **THEN** it exposes exactly the two fields `method` and `receiver` plus their Lombok-generated accessors
- **AND** no `nullability` or `producedFrom` field is added

#### Scenario: Bridge derives return-type nullability from MethodCandidate.method
- **WHEN** `MethodCallBridge` produces a callable-method `Rule` for `MethodCandidate(method, receiver)`
- **THEN** the spec's output nullness is the nullness of the return position of that method, as the `nullability` capability defines it

#### Scenario: DiscoverCallableMethodsStage produces no Nullability state
- **WHEN** `DiscoverCallableMethodsStage.run(ctx)` completes
- **THEN** the produced `CallableMethods` instance carries no precomputed `Nullability` values
- **AND** no class in `processor/src/main/java/io/github/joke/percolate/processor/stages/discover/` imports `Nullability` or `NullabilityResolver`

### Requirement: SPI types live in processor.spi and respect the package boundary

The new types `CallableMethods`, `MethodCandidate`, `Receiver`, `ThisReceiver` SHALL reside in `io.github.joke.percolate.spi`, which ships as the dedicated `percolate-spi` Gradle module (not as a sub-package of `percolate-processor`). They SHALL NOT import any class from `io.github.joke.percolate.processor.internal.graph` or `io.github.joke.percolate.processor.internal.stages.*`. This package boundary is enforced by the compile graph of the multi-module split: the `percolate-spi` module has no compile dependency on `percolate-processor`, so engine internals are unreachable from SPI sources.

The package SHALL declare `@NullMarked` via `package-info.java` (already declared; the relocated types simply respect the existing declaration).

#### Scenario: New SPI types have no forbidden imports
- **WHEN** the import statements of `CallableMethods`, `MethodCandidate`, `Receiver`, and `ThisReceiver` are inspected
- **THEN** none reference any class in `io.github.joke.percolate.processor.internal.graph.*` or `io.github.joke.percolate.processor.internal.stages.*`
- **AND** the enforcement is structural: `percolate-spi`'s `build.gradle` declares no compile dependency on `percolate-processor`, so attempting such an import fails compilation

#### Scenario: SPI types live in the percolate-spi module
- **WHEN** the location of `CallableMethods.java`, `MethodCandidate.java`, `Receiver.java`, and `ThisReceiver.java` is inspected
- **THEN** all four reside under `spi/src/main/java/io/github/joke/percolate/spi/`
- **AND** none reside under `processor/src/main/java/`

### Requirement: The index contains equal methods of different types

The index SHALL contain each callable method of the mapper and of its used types, also if two methods have the same parameter types and return type. Discovery SHALL NOT select between methods.

#### Scenario: The mapper and a used type have the same signature
- **WHEN** the mapper and a used type each have a method from `Customer` to `CustomerView`
- **THEN** `producing(<CustomerView>)` returns both candidates

#### Scenario: An inherited method exists one time
- **WHEN** a used type inherits a method through two interfaces
- **THEN** the index contains one candidate for it

### Requirement: The method with the more specific parameter wins

If more than one method accepts the source and gives the target with the same number of steps, the method SHALL win whose parameter is a subtype of the parameters of the others. If no parameter is a subtype of the other one, the processor SHALL report the ambiguity.

#### Scenario: A general and a specific parameter
- **WHEN** `Integer a(Object o)` and `Integer b(CharSequence s)` can convert a `String`
- **THEN** the generated code calls `b`, in each order of the declarations

#### Scenario: The exact type
- **WHEN** `Integer a(CharSequence s)` and `Integer b(String s)` can convert a `String`
- **THEN** the generated code calls `b`

#### Scenario: Unrelated parameters
- **WHEN** `Integer a(CharSequence s)` and `Integer b(Comparable<String> s)` can convert a `String`
- **THEN** the compilation fails with the error for an ambiguity

#### Scenario: A general method and a container
- **WHEN** `Integer f(Object o)` exists, and a `List<String>` feeds a `List<Integer>`
- **THEN** the generated code calls `f` for each element, and not for the list

#### Scenario: A more specific method that does not accept the source
- **WHEN** `Integer a(Number n)` and `Integer b(Integer i)` exist, and the source is a `Long`
- **THEN** the generated code calls `a`

### Requirement: Only instance methods that the generated class can call are conversion methods

A private or a static method of the mapper SHALL NOT be a conversion method. The same rule SHALL apply to the mapper, to its super-types and to used types.

#### Scenario: A private helper
- **WHEN** a mapper has a private method `String clean(String s)` and a default method with the same types
- **THEN** the compilation reports no ambiguity, and the private method is never called by the generated code

#### Scenario: A static method of an interface
- **WHEN** a mapper interface has a static method from `A` to `B`, and no other conversion exists
- **THEN** the compilation fails with an error of percolate, and no invalid code is generated
