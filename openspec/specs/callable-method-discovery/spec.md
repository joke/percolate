# Callable Method Discovery Spec

## Purpose

This spec defines the callable method discovery stage that walks the `@Mapper` interface's full method linearisation and produces an index of the methods that percolate can call: by the type of their result for a conversion, and by their name for a binding with `@Map(using)`. A method that is called only by its name is found by its name only.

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

### Requirement: MethodCandidate carries method and receiver

`MethodCandidate` SHALL be an immutable Lombok `@Value` type with five fields:

- `ResolvedMethod method` — the method, with its parameter types, return type and exception types resolved against the type that contains it. It also exposes the `ExecutableElement` for names, annotations and modifiers.
- `Receiver receiver` — an abstraction over the call expression's receiver (e.g. `this`).
- `List<CallParameter> parameters` — the parameters in the order of the declaration (see `expansion-strategy-spi`).
- `TypeUse result` — the type of the result, with its nullness and its marks for modifiability.
- `Optional<String> unnamed` — why the names of the parameters cannot be used, as a text for an error, or empty if they can.

`MethodCandidate` SHALL NOT carry pre-computed weights; consumers compute weight from the candidate's method and the bridge query.

#### Scenario: MethodCandidate exposes its fields
- **WHEN** a `MethodCandidate` is constructed with a method, a receiver, parameters, a result and a reason
- **THEN** `getMethod()`, `getReceiver()`, `getParameters()`, `getResult()` and `getUnnamed()` return those values

#### Scenario: MethodCandidate is value-equal
- **WHEN** two `MethodCandidate` instances are constructed with equal fields
- **THEN** they are `equal` and have equal `hashCode`s

#### Scenario: One inherited method in two containers gives two candidates
- **WHEN** two types inherit the same method from a generic base type with different type arguments
- **THEN** the candidate of each type carries the types that result from its own type arguments

#### Scenario: A class file without parameter names
- **WHEN** a method comes from a class file that does not contain the names of its parameters
- **THEN** `getUnnamed()` contains the text that names the class file and `-parameters`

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

When percolate collects the callable methods, it SHALL resolve the result to a `TypeUse`. It SHALL use the resolved return type, with the method as the scope. This includes the nullness of each type argument (see the `nullability` capability). `MethodCandidate.result` SHALL give this `TypeUse`. `MethodCallBridge` SHALL use it for the result of its `Rule`, and SHALL NOT ask for the nullness of the result.

It SHALL also resolve each parameter to a `TypeUse`, which includes its nullness. It SHALL use the resolved type of the parameter and its declaration. `MethodCandidate.parameters` SHALL give this `TypeUse`. `MethodCallBridge` SHALL use it for the premise of the parameter, and SHALL NOT ask for the nullness of a parameter.

#### Scenario: MethodCandidate exposes ExecutableElement unchanged
- **WHEN** the source of `MethodCandidate` is inspected
- **THEN** it exposes exactly the five fields `method`, `receiver`, `parameters`, `result` and `unnamed`, with the accessors that Lombok generates
- **AND** it has no `producedFrom` field

#### Scenario: Bridge derives return-type nullability from MethodCandidate.method
- **WHEN** `MethodCallBridge` produces a callable-method `Rule` for a `MethodCandidate`
- **THEN** the nullness of the result of the rule is the nullness of the return position of that method, as the `nullability` capability defines it

#### Scenario: The bridge uses the result of the candidate
- **WHEN** `MethodCallBridge` produces a callable-method `Rule` for a `MethodCandidate`
- **THEN** the result of the rule is `MethodCandidate.result`, and the bridge does not read the declaration of the method

#### Scenario: A parameter that can be null
- **WHEN** a callable method has the parameter `@Nullable String name`
- **THEN** the `TypeUse` of this parameter in `MethodCandidate.parameters` is `NULLABLE`
- **AND** the premise that `MethodCallBridge` produces for it has this `TypeUse`

### Requirement: The types for methods are in the SPI and respect the package boundary

The new types `CallableMethods`, `MethodCandidate`, `Receiver`, `ThisReceiver` SHALL reside in `io.github.joke.percolate.spi.method`, which ships as the dedicated `percolate-spi` Gradle module (not as a sub-package of `percolate-processor`). They SHALL NOT import any class from `io.github.joke.percolate.processor.internal.graph` or `io.github.joke.percolate.processor.internal.stages.*`. This package boundary is enforced by the compile graph of the multi-module split: the `percolate-spi` module has no compile dependency on `percolate-processor`, so engine internals are unreachable from SPI sources.

The package SHALL be `@NullMarked` (see `null-marking`).

#### Scenario: New SPI types have no forbidden imports
- **WHEN** the import statements of `CallableMethods`, `MethodCandidate`, `Receiver`, and `ThisReceiver` are inspected
- **THEN** none reference any class in `io.github.joke.percolate.processor.internal.graph.*` or `io.github.joke.percolate.processor.internal.stages.*`
- **AND** the enforcement is structural: `percolate-spi`'s `build.gradle` declares no compile dependency on `percolate-processor`, so attempting such an import fails compilation

#### Scenario: SPI types live in the percolate-spi module
- **WHEN** the location of `CallableMethods.java`, `MethodCandidate.java`, `Receiver.java`, and `ThisReceiver.java` is inspected
- **THEN** all four reside under `spi/src/main/java/io/github/joke/percolate/spi/method/`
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

### Requirement: CallableMethods has a query by type and a query by name

`CallableMethods` SHALL expose exactly two queries. `producing(TypeUse)` SHALL return each candidate whose resolved return type is assignable to the type, without regard to the nullness, apart from a candidate that a reader declared as called only by its name (see `explicit-conversion-method`). `named(String)` SHALL return each candidate with that method name, also such a one. Both SHALL return an empty stream if nothing matches. The interface SHALL NOT expose a mutation.

#### Scenario: producing matches covariantly
- **WHEN** `producing(<Animal>)` is invoked and the index contains `Pet adopt(Dog d)`, where `Pet` is assignable to `Animal`
- **THEN** the returned stream contains the candidate for `adopt(Dog)`

#### Scenario: producing ignores the nullness
- **WHEN** `producing(<Pet>)` is invoked for a target that is `NON_NULL`, and the index contains `@Nullable Pet find(Object key)`
- **THEN** the returned stream contains the candidate for `find`, and the engine decides if the call fits

#### Scenario: A candidate that is called only by its name
- **WHEN** the index contains `@OnlyByName Pet find(Object key)`
- **THEN** `producing(<Pet>)` does not return it, and `named("find")` returns it

#### Scenario: producing returns empty when no candidate matches
- **WHEN** `producing(<UnrelatedType>)` is invoked and no return type is assignable to it
- **THEN** the returned stream is empty

#### Scenario: producing resolves an inherited generic return type
- **WHEN** the mapper inherits `T conv(S source)` from `Base<Customer, CustomerView>` and `producing(<CustomerView>)` is invoked
- **THEN** the returned stream contains the candidate for `conv`, with the parameter type `Customer`

#### Scenario: named returns overloads and used methods
- **WHEN** the mapper has two methods `text` and a used type has one method `text`
- **THEN** `named("text")` returns three candidates

#### Scenario: named returns empty for an unknown name
- **WHEN** `named("missing")` is invoked
- **THEN** the returned stream is empty

### Requirement: The index has methods with any number of parameters

The index of callable methods SHALL contain a method independent of the number of its parameters. The index SHALL NOT read `@Ambient`.

#### Scenario: Two mapped parameters
- **WHEN** the mapper declares `default Pet adopt(Dog d, Owner o)`
- **THEN** a binding with `using = "adopt"` finds the method

### Requirement: Only one mapped parameter permits an automatic call

Without `using`, percolate SHALL call a method only if it has exactly one parameter without `@Ambient`.

#### Scenario: Two mapped parameters
- **WHEN** the mapper declares `default Pet adopt(Dog d, Owner o)`, and a binding without `using` needs a `Pet` from a `Dog`
- **THEN** percolate does not call `adopt`

#### Scenario: One mapped and one ambient parameter
- **WHEN** the mapper declares `default Price mapPrice(Integer factor, @Ambient Order order)`, and a binding needs a `Price` from an `Integer`
- **THEN** percolate can call `mapPrice`

#### Scenario: Only ambient parameters
- **WHEN** the mapper declares `default Price mapPrice(@Ambient Order order)`
- **THEN** percolate does not call it

### Requirement: The parameters of a candidate have the types of its own container

If two types inherit one method from a generic base type with different type arguments, the parameters of each candidate SHALL have the types that result from the type arguments of its own container. The order of the types in `uses` SHALL NOT change this.

#### Scenario: Two used types with a generic base type
- **WHEN** `First extends Base<Integer, Box>` and `Second extends Base<Long, Bag>` inherit `T conv(S source)`, a mapper uses both, and an `Integer` feeds a `Box` and a `Long` feeds a `Bag`
- **THEN** the generated code calls `conv` of `First` with the `Integer` and `conv` of `Second` with the `Long`, for both orders in `uses`

### Requirement: All declarations of a called method say the same to percolate

If a type inherits one method that percolate can call from two super-types, the declarations SHALL have the same inherited value at each parameter and the same `@OnlyByName`. A difference SHALL be one permanent compile error for the method, also if no mapping calls it. The error SHALL name the method and the type that inherits it, and SHALL tell the author to declare the method in this type.

#### Scenario: An ambient parameter in one declaration
- **WHEN** a used type inherits `Box box(String s, @Ambient Integer k)` and `Box box(String s, Integer k)` from two interfaces
- **THEN** the compilation fails for both orders of the names of the interfaces, and the error names `box` and the used type

#### Scenario: Two different keys
- **WHEN** one declaration has `@Ambient("a") Integer k`, and the other one has `@Ambient("b") Integer k`
- **THEN** the compilation fails with the same error

#### Scenario: Two keys from different parameter names
- **WHEN** one declaration has `@Ambient Integer a`, and the other one has `@Ambient Integer b`
- **THEN** the compilation fails with the same error

#### Scenario: Only by its name in one declaration
- **WHEN** only one of the two declarations has `@OnlyByName`
- **THEN** the compilation fails with the same error

#### Scenario: Equal annotations
- **WHEN** a used type inherits two declarations with `@Ambient("a")` at the same parameter, and the parameters have different names
- **THEN** the mapper compiles, and the parameter gets the ambient value `a`

#### Scenario: The used type declares the method
- **WHEN** the two interfaces have a different `@Ambient`, and the used type declares the method itself
- **THEN** the mapper compiles, and the declaration of the used type decides

#### Scenario: An abstract method of the mapper
- **WHEN** two super-types of a mapper declare one abstract method, and only one of them has `@Ambient` at a parameter
- **THEN** the compilation fails with the one error that percolate reports for the abstract methods of a mapper, and not with a second one for the same difference
