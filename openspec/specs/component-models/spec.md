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
