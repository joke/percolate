# Spec Delta

## ADDED Requirements

### Requirement: A literal accepts what the conversion accepts

An enum SHALL accept only the exact name of one of its constants as a literal. `BigInteger`, `BigDecimal`, `UUID`, `URI` and `Locale` SHALL accept only a text that the conversion from a text accepts at runtime.

#### Scenario: A locale with an underscore
- **WHEN** the text `"de_DE"` is given for a `Locale`
- **THEN** the compilation fails

#### Scenario: The name of a constant in small letters
- **WHEN** the text `"active"` is given for an enum with the constant `ACTIVE`
- **THEN** the compilation fails

## MODIFIED Requirements

### Requirement: Constant coercion scope

A `constant` and a `defaultValue` SHALL be a literal of the target type if exactly one form exists for this type (see `text-conversion`). The built-in forms SHALL cover the 8 primitives, their 8 wrappers, `String`, `BigInteger`, `BigDecimal`, enums, `UUID`, `URI` and `Locale`. For a type without a form, a `constant` SHALL be refused. A form SHALL say for each text if it is a value of the type, and the compiler SHALL report a text that is none.

#### Scenario: String target coerces to the raw value verbatim
- **WHEN** a `constant` with the text `"hello"` feeds a `String`
- **THEN** the generated code contains the literal `"hello"`

#### Scenario: Wrapper target coerces like its primitive
- **WHEN** a `constant` with the text `"7"` feeds an `Integer`
- **THEN** the generated code contains an expression of the type `Integer` with the value 7

#### Scenario: Out-of-scope target fails coercion
- **WHEN** a `constant` feeds a type without a form, for example a `java.util.Date`
- **THEN** the compilation fails, and the error names the text and the type

#### Scenario: An enum constant
- **WHEN** a `constant` with the text `"ACTIVE"` feeds an enum that has the constant `ACTIVE`
- **THEN** the generated code uses this constant and does not search for it by its name

#### Scenario: An unknown enum constant
- **WHEN** a `constant` with the text `"ACTIV"` feeds the same enum
- **THEN** the compilation fails, and the error names the text and the type

### Requirement: Constant coercion strictness

Coercion SHALL be strict and lossless:

- `char` SHALL accept exactly one character; any other length SHALL fail.
- `boolean` SHALL accept only `"true"` or `"false"`; any other text SHALL fail.
- numeric coercions SHALL fail on values outside the target type's range rather than truncate, and SHALL render with the correct literal suffix where required (e.g. `long` → `<n>L`).
- the raw string SHALL NOT be whitespace-trimmed before coercion.

#### Scenario: char rejects multi-character strings
- **WHEN** the text `"AB"` is given for a `char`
- **THEN** the compilation fails

#### Scenario: boolean rejects non-canonical text
- **WHEN** the text `"yes"` is given for a `boolean`
- **THEN** the compilation fails

#### Scenario: numeric overflow fails rather than truncating
- **WHEN** the text `"999"` is given for a `byte`
- **THEN** the compilation fails, because the value is out of the range of `byte`

### Requirement: Coercion failure produces a targeted diagnostic

When a constant input's value cannot be coerced to the demanded target type, the **strategy** SHALL refuse the
demand with a message identifying the offending value and the target type (e.g. `"cannot coerce 'abc' to int"`),
carrying the `Subject` of the `constant` input so an IDE underlines the written literal. The refusal SHALL be
rendered by the realisation renderer when the demand ends unrealised.

No core stage SHALL decide when to attempt a coercion or reimplement the coercion rule. Strategies SHALL NOT
emit diagnostics directly; a refusal is returned as data.

#### Scenario: Uncoercible constant underlines the constant literal
- **WHEN** a binding declares `constant = "abc"` for a target resolved as `int`
- **THEN** the strategy returns a refusal whose message names the value `'abc'` and the target type `int`
- **AND** the rendered diagnostic carries the `constant` input's subject, not the binding's

#### Scenario: The strategy emits no diagnostic itself
- **WHEN** the strategy refuses
- **THEN** it returns a refusal offer and invokes no diagnostic facility

#### Scenario: No core stage owns the coercion decision
- **WHEN** the processor's validation stages are inspected
- **THEN** none asks a form for a literal or decides when a constant applies
