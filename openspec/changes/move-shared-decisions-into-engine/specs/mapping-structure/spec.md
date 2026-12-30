# Spec Delta

## ADDED Requirements

### Requirement: A method for the pair excludes each conversion

If a method that percolate can call takes the source and returns the target type or its box, percolate SHALL use no conversion for this pair, also if the method cannot be used because of the nullness. This SHALL apply to each conversion, a built-in one and one of a third party, and a conversion SHALL NOT state it. A method that percolate generates SHALL NOT count. A method of a used type with the same parameter types and return type as a generated method SHALL NOT count for the complete return value of this method (see "A generated method does not delegate to its equal" in `conversion-goals`). Other methods SHALL still be able to give a route. The error SHALL name the method, and SHALL say how the author can hide it (see `explicit-conversion-method`).

#### Scenario: A nullable result
- **WHEN** a `String` feeds a `Status` that is not `@Nullable`, and the mapper has `@Nullable Status parse(String s)`
- **THEN** the compilation fails, and the error says that the result can be `null`

#### Scenario: An enum
- **WHEN** an enum `Other` feeds an enum `Status` with the same constants, and the mapper has `@Nullable Status find(Other o)`
- **THEN** the compilation fails, and the error says that the result can be `null`

#### Scenario: A conversion of a third party
- **WHEN** a conversion of a third party gives a `Money` for a `Cents`, and the mapper has `@Nullable Money money(Cents c)`
- **THEN** a `Cents` for a `Money` that is not `@Nullable` fails to compile, and the author of the conversion wrote no code for this

#### Scenario: A general method
- **WHEN** an `int` feeds a `long`, and the mapper has `@Nullable Long find(Object key)`
- **THEN** the compilation fails, and the error names `find` and proposes `@OnlyByName`

#### Scenario: A general method that is hidden
- **WHEN** the same method has `@OnlyByName`
- **THEN** the mapper compiles, and the `int` is widened

#### Scenario: A narrower text
- **WHEN** a `String` feeds a `short`, and the mapper has `@Nullable Short parse(String s)`
- **THEN** the compilation fails, and the generated code does not parse a `byte`

#### Scenario: A method for a different pair
- **WHEN** a `String` feeds a `long`, and the mapper has `@Nullable Integer parse(String s)`
- **THEN** the mapper compiles and uses the built-in conversion

#### Scenario: A generated method beside the conversion
- **WHEN** the mapper has the abstract method `@Nullable String text(@Nullable Integer value)`, and an `Integer` feeds a `String`
- **THEN** the mapper compiles

#### Scenario: A used method with the types of the generated one
- **WHEN** the mapper has the abstract method `String map(UUID id)`, and a used type has `String text(UUID id)`
- **THEN** the generated body converts the `UUID` itself, and does not call `text`

#### Scenario: A general method that excluded a chain of conversions
- **WHEN** an `Integer` feeds a `long`, or a `java.util.Date` feeds a `LocalDate`, and the mapper has a `@Nullable` method for the pair with an `Object` parameter
- **THEN** the compilation fails, and the error proposes `@OnlyByName`

#### Scenario: A private method
- **WHEN** the mapper has only a `private` method for the pair
- **THEN** percolate uses the built-in conversion
