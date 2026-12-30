# text-conversion Specification

## Purpose

Defines how a value of a simple type becomes a text and how a text becomes such a value: the built-in types, the form that a strategy author writes for one type, the check of a text in a declaration, and which route wins if a method of the author is also possible.

## Requirements

### Requirement: One form describes the text of a type

The SPI SHALL have a role that describes the text of one type. A form SHALL state which types it is for, how a text in a declaration becomes a value, and optionally how a value becomes a text and how a text becomes a value at runtime. A direction SHALL be code that exists or not, and percolate SHALL decide from this alone if it offers the conversion. Percolate SHALL discover the forms on the processor path. The engine SHALL NOT know a type that has a form.

#### Scenario: A form of a third party
- **WHEN** a module on the processor path has a form for `Money` with all answers
- **THEN** percolate converts `String` to `Money` and `Money` to `String`, and accepts `constant = "5 EUR"` for a `Money`

#### Scenario: A form with one direction
- **WHEN** a form gives a value for a text in a declaration and a conversion to a text, but no conversion from a text
- **THEN** a `Money` feeds a `String`, and a `String` for a `Money` fails to compile

#### Scenario: No built-in form
- **WHEN** the built-in strategies and forms are not on the processor path
- **THEN** percolate has no conversion for a text

### Requirement: A value becomes a text

A value of a primitive type, a wrapper type, `BigInteger`, `BigDecimal`, an enum, `UUID`, `URI` or `Locale` SHALL feed a `String` without a declaration. The conversion SHALL NOT throw. An enum SHALL give the name of its constant, and a `Locale` its language tag. Each other type SHALL give the text that Java defines for it.

#### Scenario: An enum with an own text
- **WHEN** an enum overrides `toString()`, and its constant `ACTIVE` feeds a `String`
- **THEN** the target is `ACTIVE`

#### Scenario: A locale
- **WHEN** the locale for German in Germany feeds a `String`
- **THEN** the target is `de-DE`

#### Scenario: A character
- **WHEN** the `char` `A` feeds a `String`
- **THEN** the target is `A` and not `65`

#### Scenario: Elements of a list
- **WHEN** a `List<UUID>` feeds a `List<String>`
- **THEN** each element is converted

### Requirement: A text becomes a value

A `String` SHALL feed a numeric primitive type, its wrapper type, `BigInteger`, `BigDecimal`, an enum, `UUID`, `URI` and `Locale` without a declaration. A text that is not a value of the type SHALL cause an exception at runtime. Percolate SHALL NOT change the text before the conversion, and SHALL NOT use a different value for a wrong text.

#### Scenario: A correct text
- **WHEN** the text `ACTIVE` feeds an enum with the constant `ACTIVE`
- **THEN** the target is this constant

#### Scenario: A wrong text
- **WHEN** the text `12a` feeds an `int`
- **THEN** the mapper throws

#### Scenario: A wrong text with a default
- **WHEN** a `@Nullable String` feeds an `int`, the binding declares `defaultValue = "0"`, and the text is empty
- **THEN** the mapper throws, because the text is present

#### Scenario: A wrong language tag
- **WHEN** the text `de_DE` feeds a `Locale`
- **THEN** the mapper throws, and the target is not an empty locale

### Requirement: A text never becomes a boolean or a character

A `String` SHALL NOT feed a `boolean`, a `char` or their wrapper types without a method of the author.

#### Scenario: A text for a boolean
- **WHEN** a `String` feeds a `boolean`, and no method converts it
- **THEN** the compilation fails

### Requirement: Only the source itself becomes a text

Percolate SHALL convert a value to a text only if this value is the source of the mapping. The result of a method SHALL NOT become a text, unless the binding names this method. A text SHALL NOT connect two types that are no text.

#### Scenario: The result of a method
- **WHEN** an `A` feeds a `String`, and the mapper has only `Status of(A a)` for an enum `Status`
- **THEN** the compilation fails

#### Scenario: The result of a named method
- **WHEN** the same binding declares `using = "of"`
- **THEN** the target is the name of the constant that `of` returns

#### Scenario: A text for the argument of a method
- **WHEN** a `String` feeds a `Money`, and the mapper has only `Money of(int cents)`
- **THEN** the text becomes an `int`, and `of` is called with it

#### Scenario: Two enums
- **WHEN** a constant of an enum has no constant with the same name in the target enum
- **THEN** the compilation fails, and percolate does not convert it through its name

### Requirement: The routes of the author win over a text conversion

If methods of the author give a route from the source to the target, percolate SHALL use this route and not a built-in conversion to a text, from a text, or of a number to `BigInteger` or `BigDecimal`. This SHALL also apply if the route needs more steps.

#### Scenario: A method for the pair
- **WHEN** the mapper has `String shortId(UUID id)`, and a `UUID` feeds a `String`
- **THEN** the generated code calls `shortId`

#### Scenario: Two methods
- **WHEN** the mapper has `Cents of(int value)` and `String show(Cents cents)`, and an `Integer` feeds a `String`
- **THEN** the generated code calls both methods

### Requirement: Two forms for one type are an error

If more than one form is for the type of a mapping, and no other route exists, the compilation SHALL fail, and the error SHALL name the forms. The order of the processor path SHALL have no effect. A type that no mapper uses SHALL cause no error.

#### Scenario: A second form for a built-in type
- **WHEN** a module has a form for `Locale`, and a `String` feeds a `Locale`
- **THEN** the compilation fails, and the error names both forms

#### Scenario: A method beside two forms
- **WHEN** the same mapper has the method `Locale parse(String tag)`
- **THEN** the mapper compiles and calls `parse`

### Requirement: A method for the pair is not replaced

If a method that percolate can call takes the source and returns the target type or its box, percolate SHALL NOT use a built-in conversion to a text, from a text, or of a number to `BigInteger` or `BigDecimal` for this pair, also if the method cannot be used because of the nullness. An abstract method of the mapper SHALL NOT count.

#### Scenario: A nullable result
- **WHEN** a `String` feeds a `Status` that is not `@Nullable`, and the mapper has `@Nullable Status parse(String s)`
- **THEN** the compilation fails, and the error says that the result can be `null`

#### Scenario: A generated method beside the conversion
- **WHEN** the mapper has the abstract method `@Nullable String text(@Nullable Integer value)`, and an `Integer` feeds a `String`
- **THEN** the mapper compiles

#### Scenario: A private method
- **WHEN** the mapper has only a `private` method for the pair
- **THEN** percolate uses the built-in conversion
