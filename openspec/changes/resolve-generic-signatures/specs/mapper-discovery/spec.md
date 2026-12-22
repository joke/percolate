# Spec Delta

## MODIFIED Requirements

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
