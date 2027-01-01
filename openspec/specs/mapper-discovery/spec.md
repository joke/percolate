# Mapper Discovery Spec

## Purpose

`DiscoverAbstractMethodsStage` is the first pipeline stage. It walks a `@Mapper`-annotated `TypeElement` (and its supertypes) and produces a `MapperShape` carrying the type plus the list of abstract methods that need to be realised. It ignores default, concrete, static, private, and `Object`-inherited methods, and substitutes generic type arguments so inherited methods are reported with concrete parameter and return types.

## Requirements

### Requirement: Abstract methods on a @Mapper type SHALL be discovered

`DiscoverAbstractMethodsStage` SHALL accept a `@Mapper`-annotated `TypeElement` and produce a `MapperShape` carrying the type and the list of abstract methods that the type declares or inherits.

#### Scenario: Locally declared abstract method is discovered

- **WHEN** the `@Mapper` interface declares `Human mapHuman(Person person);`
- **THEN** the resulting `MapperShape.abstractMethods` contains an `ExecutableElement` for `mapHuman`

#### Scenario: Multiple methods are discovered in declaration order

- **WHEN** the `@Mapper` interface declares two abstract methods `mapA` then `mapB`
- **THEN** the resulting `MapperShape.abstractMethods` contains both, with `mapA` ordered before `mapB`

### Requirement: Inherited abstract methods SHALL be included with generic substitution

Discovery SHALL include abstract methods inherited from super-interfaces and abstract super-classes. Generic type parameters SHALL be substituted with the type arguments supplied by the discovered `@Mapper`. Each discovered method SHALL carry its substituted parameter types, return type and exception types, and every later stage SHALL use these types instead of the types of the declaration.

#### Scenario: Generic super-interface contributes a substituted abstract method

- **WHEN** there exists `interface BaseMapper<I, O> { O map(I input); }`
- **AND** the `@Mapper` is `interface PersonMapper extends BaseMapper<Person, Human> {}`
- **THEN** `MapperShape.abstractMethods` contains the method `map` with the substituted return type `Human` and the single substituted parameter type `Person`

#### Scenario: Abstract super-class contributes inherited abstract methods

- **WHEN** there exists `abstract class BaseMapper { abstract Human mapHuman(Person p); }`
- **AND** the `@Mapper` is `abstract class PersonMapper extends BaseMapper {}`
- **THEN** `MapperShape.abstractMethods` contains an `ExecutableElement` for `mapHuman`

#### Scenario: A mapper with only inherited generic methods is realised

- **WHEN** there exists `interface BaseMapper<I, O> { O map(I input); }`
- **AND** the `@Mapper` is `interface ColorMapper extends BaseMapper<Color, ColorView> {}` and both types are enums with the same constants
- **THEN** compilation succeeds, and the generated class is the same as for a mapper that declares `ColorView map(Color input)` itself, except for the supertype

### Requirement: Implemented methods SHALL NOT be discovered

Default methods, concrete super-class methods, and any abstract method that has been overridden by a non-abstract subtype member SHALL NOT appear in `MapperShape.abstractMethods`.

#### Scenario: Default method is skipped

- **WHEN** the `@Mapper` interface declares `default Human helper(Person p) { return null; }`
- **THEN** `helper` is not present in `MapperShape.abstractMethods`

#### Scenario: Concrete method on an abstract super-class is skipped

- **WHEN** an abstract `@Mapper` extends a class that provides a concrete (non-abstract) method `Person identity(Person p)`
- **THEN** `identity` is not present in `MapperShape.abstractMethods`

#### Scenario: Default method on a sub-interface implements an abstract from a parent

- **WHEN** there exists `interface A { Human map(Person p); }`
- **AND** there exists `interface B extends A { default Human map(Person p) { return new Human(); } }`
- **AND** the `@Mapper` is `interface PersonMapper extends B {}`
- **THEN** `map` is not present in `MapperShape.abstractMethods`

### Requirement: Object methods SHALL NOT be discovered

Methods inherited from `java.lang.Object` (`equals`, `hashCode`, `toString`, etc.) SHALL NOT appear in `MapperShape.abstractMethods`, even if they are abstract on the type's hierarchy.

#### Scenario: equals/hashCode/toString on an abstract class are skipped

- **WHEN** the `@Mapper` is an abstract class that re-declares `equals`, `hashCode`, or `toString` as abstract
- **THEN** none of those methods appear in `MapperShape.abstractMethods`

### Requirement: Static and private methods SHALL NOT be discovered

Static methods and private methods on the `@Mapper` type or its hierarchy SHALL NOT appear in `MapperShape.abstractMethods`.

#### Scenario: Static interface method is skipped

- **WHEN** the `@Mapper` interface declares a static factory method
- **THEN** the static method is not present in `MapperShape.abstractMethods`

#### Scenario: Private interface method is skipped

- **WHEN** the `@Mapper` interface declares a private helper method
- **THEN** the private method is not present in `MapperShape.abstractMethods`

### Requirement: Discovery SHALL NOT gate on parameter count

`DiscoverAbstractMethodsStage` SHALL discover an abstract mapper method regardless of how many parameters it
declares, including zero. Parameter count SHALL play no part in `AbstractMethodFilter`'s decision, which
turns only on the method being abstract and not inherited from `java.lang.Object`.

`@Ambient` parameters SHALL be discovered as ordinary parameters here; the ambient reading of the annotation
belongs to later stages (see `ambient-parameters`).

#### Scenario: A two-parameter abstract method is discovered

- **WHEN** the `@Mapper` interface declares `OrderView map(Customer customer, Address address);`
- **THEN** `MapperShape.abstractMethods` contains an `ExecutableElement` for `map`

#### Scenario: A method whose parameters share a type is discovered

- **WHEN** the `@Mapper` interface declares `Diff compare(Person before, Person after);`
- **THEN** `MapperShape.abstractMethods` contains an `ExecutableElement` for `compare`

#### Scenario: A method with an @Ambient parameter is discovered unchanged

- **WHEN** the `@Mapper` interface declares `OrderView map(Customer customer, @Ambient Order order);`
- **THEN** `MapperShape.abstractMethods` contains an `ExecutableElement` for `map`, with both parameters
  present

#### Scenario: An inherited multi-parameter abstract method is discovered with substitution

- **WHEN** there exists `interface BaseMapper<A, B, O> { O combine(A a, B b); }`
- **AND** the `@Mapper` is `interface OrderMapper extends BaseMapper<Customer, Address, OrderView> {}`
- **THEN** `MapperShape.abstractMethods` contains an `ExecutableElement` for `combine` whose return type is
  `OrderView` and whose parameter types are `Customer` and `Address`

### Requirement: One method from two super-types is one method

If two super-types of a mapper declare the same abstract method, percolate SHALL generate it one time. It SHALL implement the one declaration that satisfies all of them: its result fits each declared result by type and nullness, it takes each value that a declaration takes, and it declares no checked exception that another declaration does not allow. If no declaration does this, or if the declarations have different mapping declarations (what the directive readers find), this SHALL be a compile error. Different marks for modifiability are also a compile error (see the requirement "Two super-types agree on the marks for modifiability").

#### Scenario: Two interfaces
- **WHEN** a mapper extends two interfaces that both declare `B map(A a)`
- **THEN** the mapper compiles with one method `map`

#### Scenario: One declaration throws less
- **WHEN** `map` throws `IOException` in one interface and nothing in the other
- **THEN** the generated `map` declares no checked exception

#### Scenario: No declaration satisfies all
- **WHEN** `map` throws `IOException` in one interface and `InterruptedException` in the other
- **THEN** the compilation fails, and the error states that two supertypes declare the method

#### Scenario: Different annotations
- **WHEN** only one of the two declarations has a `@Map` annotation
- **THEN** the compilation fails, and the error states that the declarations are different

### Requirement: Two super-types agree on the marks for modifiability

If two super-types of a mapper declare the same abstract method with different marks for modifiability (see `collection-modifiability`), this SHALL be a compile error, and the error SHALL say so. This SHALL apply to the result, to each parameter and to each part of their types, also where a mark has no effect. The names of the super-types SHALL NOT decide what percolate generates.

#### Scenario: A mark at the result of one declaration
- **WHEN** one interface declares `@Unmodifiable List<A> map(List<A> a)`, and the other one declares `List<A> map(List<A> a)`
- **THEN** the compilation fails for both orders of the names of the interfaces, and the error states that the modifiability is different

#### Scenario: A mark at a parameter of one declaration
- **WHEN** both interfaces declare `@Unmodifiable List<A> map(List<A> a)`, and only one of them marks the parameter as `@Unmodifiable`
- **THEN** the compilation fails with the same error

#### Scenario: A mark at a part of one declaration
- **WHEN** one interface returns `List<@Unmodifiable List<A>>`, and the other one returns `List<List<A>>`
- **THEN** the compilation fails with the same error

#### Scenario: A mark from a type argument
- **WHEN** a mapper extends `First<@Unmodifiable List<A>>`, where `First<T>` declares `T map(List<A> a)`, and an interface that declares `List<A> map(List<A> a)`
- **THEN** the compilation fails with the same error

#### Scenario: A result type below another
- **WHEN** one interface returns `Collection<A>`, and the other one returns `@Unmodifiable List<A>`
- **THEN** the compilation fails with the same error

#### Scenario: Equal marks
- **WHEN** one interface returns `@Unmodifiable List<A>`, and the other one returns `@Immutable List<A>`
- **THEN** the mapper compiles, and the result refuses a change

#### Scenario: Modifiable and no mark
- **WHEN** one interface returns `@Modifiable List<A>`, and the other one returns `List<A>`
- **THEN** the mapper compiles, and the result can be changed

#### Scenario: The mapper declares the method
- **WHEN** the two interfaces have different marks, and the mapper declares `@Unmodifiable List<A> map(List<A> a)` itself
- **THEN** the mapper compiles, and the result refuses a change

### Requirement: A method without support is refused with a reason

An abstract method with type parameters, an abstract method that returns `void`, and a mapper with type parameters SHALL be compile errors that name the reason.

#### Scenario: A generic method
- **WHEN** a mapper declares `<X> List<X> copy(List<X> s)`
- **THEN** the compilation fails, and the error states that a mapper method cannot have type parameters

### Requirement: A missing conversion names an unusable method

If a conversion is missing and a method of the mapper or of a used type would give it, but the generated class cannot call that method, the error SHALL name the method and the reason (private, static, or not visible).

#### Scenario: A private method
- **WHEN** `String map(Integer a)` has only `private String conv(Integer a)`
- **THEN** the error says that `conv` is private

### Requirement: A mapping declaration on a method with a body is refused

A method of the mapper that has a body and carries a mapping declaration SHALL be a permanent compile error at that method. This SHALL apply to `default`, concrete, `static` and `private` methods, and to inherited methods. A method SHALL get one error for all its declarations. The annotation of a parameter that only names a scope input SHALL be allowed.

#### Scenario: A default method with a mapping annotation
- **WHEN** a mapper declares `@Map(target = "name", source = "item.name") default Item copy(Item item) { … }`
- **THEN** the compilation fails with one error at `copy`, and the error says that the annotations have no effect because the method has a body

#### Scenario: A malformed annotation
- **WHEN** a `default` method carries `@Map(target = "name")`, which has no source
- **THEN** the only error is that the annotations of the method have no effect

#### Scenario: An inherited method
- **WHEN** a mapper extends an interface with a `default` method that carries `@Ignore(target = "name")` or `@Unmapped(source = ERROR)`
- **THEN** the compilation of the mapper fails with this error

#### Scenario: An overridden declaration
- **WHEN** a mapper overrides an inherited abstract method that carries `@Map` with a `default` method without annotations
- **THEN** the mapper compiles

#### Scenario: An ambient parameter
- **WHEN** a `default` method has an `@Ambient` parameter and no mapping annotation
- **THEN** the mapper compiles

#### Scenario: Errors of other methods
- **WHEN** one method with a body carries a mapping annotation, and a different method names a source that does not exist
- **THEN** both errors are reported
