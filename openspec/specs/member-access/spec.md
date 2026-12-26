# member-access Specification

## Purpose

Defines which constructors, methods and fields of a class percolate can use in generated code, and which types these members have at the place where the class is used.

## Requirements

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

#### Scenario: A public field behind an inaccessible getter
- **WHEN** a class in a different package has a public field and a package-private getter of one name
- **THEN** the field is read

### Requirement: Only members with accessible types are used

Percolate SHALL NOT use a member whose type, or the type of one of its parameters, names a class that the generated class cannot access, also as a type argument, an array component or a wildcard bound.

#### Scenario: A getter with a package-private type
- **WHEN** a public getter of a class in a different package returns a package-private type, or an array or a list of it
- **THEN** the compilation fails with an error of percolate that names the getter, and no invalid code is generated

### Requirement: A hidden field is not read

Percolate SHALL NOT read a field that a class between the queried type and the declaring class hides with a field of the same name.

#### Scenario: A hidden field
- **WHEN** a class declares a private or a static field with the name of a public field of its superclass
- **THEN** the field of the superclass is not a property of the class

### Requirement: A member has the types of its use

The type of a member SHALL be the type that it has for the type arguments of its use, also if a super-type declares the member. This SHALL include the nullness of the type arguments.

#### Scenario: Two generic beans
- **WHEN** a mapper maps `Box<A>` to `Box<C>`, and has `C one(A a)`
- **THEN** the generated code calls `one` for the content, and the code compiles without a warning

#### Scenario: A generic base class
- **WHEN** `class Order extends BaseEntity<Long>` inherits `getId()` and `setId(T id)`
- **THEN** the property `id` has the type `Long` as a source and as a target

#### Scenario: A nullable type argument
- **WHEN** a mapper maps `Box<@Nullable A>` to a target whose content is non-null
- **THEN** the compilation reports that the content can be null

#### Scenario: A wildcard in a source
- **WHEN** a source has the type `Box<? extends Number>`
- **THEN** its content has the type `Number`

#### Scenario: The elements of a wildcard source
- **WHEN** a source `Items<? extends Number>` has a `List<T> getItems()`, and the target takes a `List<Number>`
- **THEN** the elements are copied, and the code compiles

#### Scenario: A wildcard in a target
- **WHEN** a mapping creates an object of a type with a wildcard
- **THEN** the compilation fails, and the error says to write a type argument

#### Scenario: A raw type
- **WHEN** a source or a target is a raw type
- **THEN** its members have the types that Java gives them for a raw type

### Requirement: Each setter of a property is considered

If a property has more than one setter or builder method, the one with the declared type of the source SHALL win, then the one with the type of its value, then the most specific one that fits as in Java, then the one whose type a conversion method gives. If the source can be absent and has no default, a type that accepts absence SHALL win over one that does not. The order in the source text SHALL NOT have an effect.

#### Scenario: Two setters
- **WHEN** a class has `setAge(String)` and `setAge(int)`, and the source is an `int`
- **THEN** the generated code calls `setAge(int)`, independent of their order

#### Scenario: An Optional source
- **WHEN** a class has `setX(Optional<String>)` and `setX(String)`, and the source is an `Optional<String>`
- **THEN** the generated code calls `setX(Optional<String>)`

#### Scenario: A nullable source
- **WHEN** a class has `setX(String)` and `setX(@Nullable Object)`, and the source is a `@Nullable String` without a default
- **THEN** the generated code calls `setX(@Nullable Object)`

#### Scenario: A default
- **WHEN** a property has two setters, and its `@Map` has a `source` and a `defaultValue`
- **THEN** the source selects the setter as without a default

#### Scenario: A conversion method
- **WHEN** no setter accepts the source type, and a method of the mapper gives the type of one setter from it
- **THEN** the generated code calls the method and then this setter

#### Scenario: Declared parts
- **WHEN** a class has `setX(String)` and `setX(Inner)`, and the mapper declares `x.name` only
- **THEN** the generated code creates an `Inner`

#### Scenario: No setter is selected
- **WHEN** the source selects more than one setter, or none
- **THEN** the compilation fails, and the error names the types that the property accepts

### Requirement: A class that cannot be created is refused

Percolate SHALL report an error for a target that is an abstract class or an interface without a builder, for an inner class that needs an outer instance, and for a constructor or an accessor that declares a checked exception. The error SHALL name the reason and propose a method of the author.

#### Scenario: An abstract class
- **WHEN** the target is an abstract class without a builder
- **THEN** the compilation fails with an error of percolate, and no invalid code is generated

#### Scenario: A checked exception
- **WHEN** a getter of the source declares `throws IOException`
- **THEN** the compilation fails, and the error names the getter and the exception
