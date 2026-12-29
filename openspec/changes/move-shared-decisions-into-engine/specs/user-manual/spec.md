# Spec Delta

## ADDED Requirements

### Requirement: The manual separates the decisions of percolate from an extension

The page for authors SHALL list the decisions that percolate makes for each extension: a method of the author excludes a conversion for the same pair, two text forms are refused, an absent source is explained, and a method with `@OnlyByName` is not found by its types. It SHALL say that an extension needs no code for them. It SHALL show how a reader declares an inherited parameter.

#### Scenario: An own conversion
- **WHEN** an author reads the part about conversions
- **THEN** it says that a method of the author wins, and the example contains no check for it

#### Scenario: A mapper that no longer compiles
- **WHEN** a mapper has a `@Nullable` method for a pair that a conversion handled before 2.0.0
- **THEN** the migration page shows this case and its solutions, one of them `@OnlyByName`

### Requirement: The manual documents a method that is called only by its name

The page about conversion methods SHALL explain `@OnlyByName`, with a compiled example of a general method that would exclude a conversion. It SHALL say that `using` still calls the method, that an overriding method repeats the annotation, and what to do for a class of a library.

#### Scenario: A helper method
- **WHEN** an author has a general helper method with a `@Nullable` result
- **THEN** the page shows how the mapper keeps it without an effect on other mappings
