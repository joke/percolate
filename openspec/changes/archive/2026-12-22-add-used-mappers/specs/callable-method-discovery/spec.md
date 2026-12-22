# Spec Delta

## MODIFIED Requirements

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
