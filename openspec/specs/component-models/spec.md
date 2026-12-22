# component-models Specification

## Purpose

Lets a dependency injection framework discover and construct a generated mapper. This spec defines the supported component models, the annotations that each model puts on the generated class, and the diagnostics for a selection that is not usable.

## Requirements

### Requirement: A compiler option selects the component model

The processor SHALL select one component model for all mappers in a compilation from the option `percolate.component.model`. The accepted tokens SHALL be `default`, `spring`, `jakarta`, `javax` and `cdi`. The match SHALL ignore case and surrounding spaces. An absent or empty value SHALL select `default`.

#### Scenario: An absent option selects the default model
- **WHEN** a mapper is compiled without `percolate.component.model`
- **THEN** the generated source is the same as with `-Apercolate.component.model=default`

#### Scenario: The token match ignores case
- **WHEN** a mapper is compiled with `-Apercolate.component.model=Spring`
- **THEN** the `spring` model is selected

#### Scenario: The selection applies to each mapper
- **WHEN** two mappers are compiled together with `-Apercolate.component.model=spring`
- **THEN** both generated classes carry the annotations of the `spring` model

### Requirement: The default model adds no annotations

The `default` model SHALL add no annotation to the generated class or to its constructor.

#### Scenario: Plain Java output
- **WHEN** a mapper is compiled with the `default` model
- **THEN** `@Generated` is the only annotation on the generated class
- **AND** the constructor has no annotation

### Requirement: The spring model makes the mapper a Spring component

The `spring` model SHALL annotate the generated class with `org.springframework.stereotype.Component`. It SHALL add no annotation to the constructor.

#### Scenario: Spring annotations
- **WHEN** a mapper is compiled with the `spring` model
- **THEN** the generated class carries `@Component`
- **AND** the constructor has no annotation

### Requirement: The jakarta and javax models use the standard inject annotations

The `jakarta` model SHALL annotate the generated class with `jakarta.inject.Singleton` and its constructor with `jakarta.inject.Inject`. The `javax` model SHALL use `javax.inject.Singleton` and `javax.inject.Inject` in the same positions. The processor SHALL NOT select a namespace from the classpath.

#### Scenario: Jakarta annotations
- **WHEN** a mapper is compiled with the `jakarta` model
- **THEN** the generated class carries `jakarta.inject.Singleton` and the constructor carries `jakarta.inject.Inject`

#### Scenario: Javax annotations
- **WHEN** a mapper is compiled with the `javax` model
- **THEN** the generated class carries `javax.inject.Singleton` and the constructor carries `javax.inject.Inject`

#### Scenario: Both namespaces are on the classpath
- **WHEN** a mapper is compiled with the `javax` model and both inject APIs are on the classpath
- **THEN** the generated source uses only the `javax.inject` annotations

### Requirement: The cdi model makes the mapper a dependent CDI bean

The `cdi` model SHALL annotate the generated class with `jakarta.enterprise.context.Dependent` and its constructor with `jakarta.inject.Inject`.

#### Scenario: CDI annotations
- **WHEN** a mapper is compiled with the `cdi` model
- **THEN** the generated class carries `@Dependent` and the constructor carries `@Inject`

### Requirement: An unknown component model is a compile error

If the option contains an unknown token, the processor SHALL report an error at the mapper type. The message SHALL contain the token and all accepted tokens. The processor SHALL NOT write a source file for that mapper, and SHALL NOT use a different model instead.

#### Scenario: Misspelled token
- **WHEN** a mapper is compiled with `-Apercolate.component.model=sprnig`
- **THEN** compilation fails with an error that names `sprnig` and lists `default`, `spring`, `jakarta`, `javax` and `cdi`
- **AND** no source file is written for the mapper

### Requirement: A missing framework annotation is a compile error

If an annotation type of the selected model is not on the compile classpath, the processor SHALL report an error at the mapper type. The message SHALL contain the name of the missing type and the model token. The processor SHALL NOT write a source file for that mapper.

#### Scenario: Spring is not on the classpath
- **WHEN** a mapper is compiled with the `spring` model and `org.springframework.stereotype.Component` is not on the compile classpath
- **THEN** compilation fails with an error that names `org.springframework.stereotype.Component` and `spring`
- **AND** no source file is written for the mapper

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
