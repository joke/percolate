# used-mappers Specification

## Purpose

Lets a mapper use the conversion methods of other mappers and of handwritten classes. This spec defines the declaration, the methods that a used type contributes, the precedence between equal methods, and the diagnostics for a declaration that is not usable.

## Requirements

### Requirement: A mapper declares the types that it uses

`@Mapper` SHALL have an optional member `uses` that contains classes. A used type SHALL be a `@Mapper` type or a handwritten class or interface. A type that occurs more than one time SHALL have the same effect as one occurrence. An absent or empty `uses` SHALL NOT change the generated source.

#### Scenario: A mapper uses a different mapper
- **WHEN** `OrderMapper` declares `uses = CustomerMapper.class` and must map a `Customer` property to a `CustomerView` property
- **THEN** the generated code calls the method of `CustomerMapper` on the used instance

#### Scenario: A mapper uses a handwritten class
- **WHEN** a mapper declares `uses = DateHelper.class` and `DateHelper` has the method `public String format(Instant instant)`
- **THEN** percolate uses `format` to map an `Instant` to a `String`

#### Scenario: A mapper without uses
- **WHEN** a mapper does not declare `uses`
- **THEN** the generated class has no constructor parameter and no field for a used type

### Requirement: Accessible instance methods of a used type are conversion methods

Percolate SHALL offer each instance method of a used type, declared or inherited, under the same parameter rules as a method of the mapper itself. The method SHALL be accessible from the package of the mapper. Private methods, static methods and methods that `java.lang.Object` declares SHALL NOT be offered.

#### Scenario: Inherited generic method
- **WHEN** `CustomerMapper` extends `BaseMapper<Customer, CustomerView>` and a mapper uses it
- **THEN** the inherited method is offered as a conversion from `Customer` to `CustomerView`

#### Scenario: Method that is not accessible
- **WHEN** a used type in a different package has a package-private conversion method
- **THEN** percolate does not use that method

#### Scenario: Static method
- **WHEN** a used type has a static conversion method
- **THEN** percolate does not use that method

#### Scenario: Ambient parameter
- **WHEN** a method of a used type has an `@Ambient` parameter and the mapper method publishes a value of that name
- **THEN** the generated call passes that value

#### Scenario: Element mapping
- **WHEN** a mapper maps a `List<Customer>` to a `List<CustomerView>` and uses `CustomerMapper`
- **THEN** the generated code calls the method of `CustomerMapper` for each element

### Requirement: The methods of the mapper itself have precedence

If two available methods have the same parameter types in the same order and the same return type, the usual cost SHALL decide first. At equal cost, a method of the mapper itself SHALL win over a method of a used type, and between used types the type that is first in `uses` SHALL win. Two equal methods of one type SHALL be an ambiguity. The method name SHALL NOT have an effect.

#### Scenario: The mapper and a used type have the same signature
- **WHEN** the mapper and a used type each have a method from `Customer` to `CustomerView`
- **THEN** the generated code calls the method of the mapper

#### Scenario: The method of the mapper is abstract
- **WHEN** the mapper declares an abstract method from `Customer` to `CustomerView` and a used type has a method with the same types
- **THEN** percolate generates the body of the abstract method and does not delegate it to the used type

#### Scenario: Two used types have the same signature
- **WHEN** `uses = {First.class, Second.class}` and both types have a method from `Customer` to `CustomerView`
- **THEN** the generated code calls the method of `First`

#### Scenario: Two methods have different names
- **WHEN** the mapper has `toView(Customer)`, a used type has `map(Customer)`, and both return `CustomerView`
- **THEN** the generated code calls `toView`

#### Scenario: One used type has two equal methods
- **WHEN** a used type has two methods from `Customer` to `CustomerView`, and the mapper has none
- **THEN** the compilation fails and the error names both methods

#### Scenario: Only the used method satisfies the target
- **WHEN** the own method returns `@Nullable CustomerView`, the used method returns `CustomerView`, and the target is non-null
- **THEN** the generated code calls the method of the used type

### Requirement: Different signatures compete by cost

If two available methods have different parameter types or return types, percolate SHALL select by the usual cost. The location of a method SHALL NOT add cost. If the costs are equal, the method of the mapper itself SHALL win, then the order of `uses` SHALL decide.

#### Scenario: A used type has the closer return type
- **WHEN** an `AnimalView` is necessary, the mapper has a method that returns the subclass `DogView`, and a used type has a method with the same parameter type that returns `AnimalView`
- **THEN** the generated code calls the method of the used type

### Requirement: Cyclic uses declarations are a compile error

If a mapper uses itself, directly or through other mappers, the processor SHALL report an error at the mapper type. The message SHALL name the mappers in the cycle. The processor SHALL NOT write a source file for that mapper. The rule SHALL apply to each component model.

#### Scenario: Two mappers use each other
- **WHEN** `OrderMapper` uses `CustomerMapper` and `CustomerMapper` uses `OrderMapper`
- **THEN** compilation fails with an error that names both mappers

#### Scenario: A mapper uses itself
- **WHEN** a mapper contains its own type in `uses`
- **THEN** compilation fails with an error that names the mapper

#### Scenario: Two paths to one mapper
- **WHEN** `OrderMapper` uses `CustomerMapper` and `ItemMapper`, and both use `PriceMapper`
- **THEN** compilation succeeds

### Requirement: A used type that is not usable is a compile error

The processor SHALL report an error at the `uses` declaration if a used type is not a class or an interface, or declares type parameters. The message SHALL name the type and the cause. A used type that is not accessible from the package of the mapper SHALL also fail the compilation: `javac` rejects the class literal in the declaration, so percolate reports no error of its own. In each case the processor SHALL NOT write a source file for that mapper.

#### Scenario: Primitive type
- **WHEN** a mapper declares `uses = int.class`
- **THEN** compilation fails with an error that names `int`

#### Scenario: Generic type
- **WHEN** a mapper declares `uses = BaseMapper.class` and `BaseMapper` has type parameters
- **THEN** compilation fails with an error that names `BaseMapper`

#### Scenario: Type that is not accessible
- **WHEN** a mapper declares a package-private class of a different package in `uses`
- **THEN** compilation fails with an error from `javac` that names the class

### Requirement: Each declared used type is a dependency

The generated class SHALL depend on each declared used type, also if no generated method calls it. The dependencies SHALL have the order of `uses`. The constructor then depends only on the declaration, and not on the mappings.

#### Scenario: A used type is not necessary for a mapping
- **WHEN** a mapper declares two used types and its methods call only one of them
- **THEN** the constructor has a parameter for both types, in the order of `uses`
