# Spec Delta

## MODIFIED Requirements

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
