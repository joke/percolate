# Spec Delta

## Purpose

Defines which constructors, methods and fields of a class percolate can use in generated code, and which types these members have at the place where the class is used.

## ADDED Requirements

### Requirement: Only accessible members are used

Percolate SHALL use a constructor, a method or a field only if the generated class can access it and its class. If a declared name exists only as a member that is not accessible, the error SHALL state this.

#### Scenario: A Lombok builder in a different package
- **WHEN** a class with `@Builder` is in a different package, and its constructor is package-private
- **THEN** the generated code uses the builder and compiles

#### Scenario: A package-private setter
- **WHEN** a property has only a package-private setter, and the mapper is in a different package
- **THEN** the compilation fails, and the error states that `setNote` is not accessible

#### Scenario: The same package
- **WHEN** the mapper and the class are in the same package
- **THEN** package-private members are used

### Requirement: A member has the types of its use

The type of a member SHALL be the type that it has for the type arguments of its use, also if a super-type declares the member. This SHALL include the nullness of the type arguments.

#### Scenario: Two generic beans
- **WHEN** a mapper maps `Box<A>` to `Box<C>`, and has `C one(A a)`
- **THEN** the generated code calls `one` for the content, and the code compiles without a warning

#### Scenario: A generic base class
- **WHEN** `class Order extends BaseEntity<Long>` inherits `getId()` and `setId(T id)`
- **THEN** the property `id` has the type `Long` as a source and as a target

### Requirement: Each setter of a property is considered

If a property has more than one setter or builder method, the one with the type of the source SHALL win, then the most specific one that fits as in Java. The order in the source text SHALL NOT have an effect.

#### Scenario: Two setters
- **WHEN** a class has `setAge(String)` and `setAge(int)`, and the source is an `int`
- **THEN** the generated code calls `setAge(int)`, independent of their order

### Requirement: A class that cannot be created is refused

Percolate SHALL report an error for a target that is an abstract class or an interface without a builder, for an inner class that needs an outer instance, and for a constructor or an accessor that declares a checked exception. The error SHALL name the reason and propose a method of the author.

#### Scenario: An abstract class
- **WHEN** the target is an abstract class without a builder
- **THEN** the compilation fails with an error of percolate, and no invalid code is generated

#### Scenario: A checked exception
- **WHEN** a getter of the source declares `throws IOException`
- **THEN** the compilation fails, and the error names the getter and the exception
