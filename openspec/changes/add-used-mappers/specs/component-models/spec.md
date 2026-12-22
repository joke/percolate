# Spec Delta

## ADDED Requirements

### Requirement: Each model accepts used types through the constructor

For a mapper with used types, each component model SHALL generate one public constructor with one parameter for each used type. The parameter type SHALL be the declared used type, not its implementation. In the models `spring`, `jakarta`, `javax` and `cdi`, this SHALL be the only constructor, and it SHALL carry the constructor annotations of the model.

#### Scenario: Spring injects a used mapper
- **WHEN** `OrderMapper` uses `CustomerMapper` and is compiled with the `spring` model
- **THEN** the generated class has exactly one constructor, and its parameter has the type `CustomerMapper`

#### Scenario: Jakarta injects a used mapper
- **WHEN** `OrderMapper` uses `CustomerMapper` and is compiled with the `jakarta` model
- **THEN** the only constructor carries `@Inject` and has a parameter of the type `CustomerMapper`

#### Scenario: A handwritten type without a no-arg constructor
- **WHEN** a mapper uses an interface or a class without a no-arg constructor, and is compiled with the `spring` model
- **THEN** compilation succeeds, because the container supplies the instance

### Requirement: The default model creates the used types

For a mapper with used types, the `default` model SHALL also generate a public constructor without parameters. It SHALL create a new instance of each used type and give it to the constructor with parameters. For a `@Mapper` type, the instance SHALL be of its generated class. For a handwritten type, the instance SHALL be of the type itself.

#### Scenario: Plain Java use
- **WHEN** `OrderMapper` uses `CustomerMapper` and is compiled with the `default` model
- **THEN** `new OrderMapperImpl()` gives a mapper that works
- **AND** `new OrderMapperImpl(customerMapper)` gives a mapper that uses the supplied instance

#### Scenario: Used mappers have used mappers
- **WHEN** `OrderMapper` uses `CustomerMapper`, and `CustomerMapper` uses `AddressMapper`
- **THEN** `new OrderMapperImpl()` gives a mapper that works

### Requirement: The default model rejects a type that it cannot create

In the `default` model, the processor SHALL report an error at the `uses` declaration if it cannot create a used type. A handwritten type SHALL be a class that is not abstract and not an inner class, with a no-arg constructor that is accessible from the package of the mapper. The generated class of a `@Mapper` type SHALL also have such a constructor, if that class is already compiled. The processor SHALL NOT write a source file for that mapper.

#### Scenario: Constructor with parameters
- **WHEN** a mapper uses a handwritten class that has only a constructor with parameters
- **THEN** compilation fails with an error that names the class and the missing no-arg constructor

#### Scenario: Handwritten interface
- **WHEN** a mapper uses an interface that is not a `@Mapper` type
- **THEN** compilation fails with an error that names the interface

#### Scenario: Mapper from a library with a different model
- **WHEN** a used mapper comes from a library, and its generated class has only a constructor with parameters
- **THEN** compilation fails with an error that names the used mapper
