# Proposal

## Why

Percolate does not convert a `String` to or from a simple type such as `UUID`, an enum or a number. Each mapper needs a method for it. MapStruct has these conversions. Also, `constant` and `defaultValue` accept only primitives, their wrappers and `String`, and a third party cannot add a type: the list is fixed in a static class.

## What Changes

- The new SPI interface `TextForm` describes how one type is written as a text. One class for each type gives the conversion to a text, the conversion from a text, and the literal for `constant` and `defaultValue`. A third party can add its own types.
- Built-in forms for the primitives and their wrappers, `String`, `BigInteger`, `BigDecimal`, enums, `UUID`, `URI` and `Locale`.
- Percolate converts these types to a `String` and from a `String` without a declaration. `boolean` and `char` are converted only to a `String`.
- The conversion from a `String` can throw at runtime. It is the first built-in conversion with this property, and it is marked as `partial`: each route that cannot throw wins.
- `constant` and `defaultValue` accept each type that has a form, for example `constant = "ACTIVE"` for an enum. The compiler checks the text.
- Integers feed a `BigInteger` or a `BigDecimal`, and a `BigInteger`, a `double` or a `float` feeds a `BigDecimal`. Only a source that is a number is converted.
- A route through methods of the author wins over each of these new conversions. A method for the pair that cannot be used because of its nullness stays an error. A mapper that compiles today keeps its conversions, except that a name of `using` that several methods share can become ambiguous.
- **BREAKING**: a `defaultValue` for an enum, `BigDecimal`, `BigInteger`, `UUID`, `URI` or `Locale` is now a literal. Before, percolate gave the text to a method of the mapper that takes a `String`.
- **BREAKING** (SPI): `LiteralCoercion` is removed. `ResolveCtx` gets an abstract method for the forms.

Not in this change:

- `String` to `boolean` or `char`. `Boolean.parseBoolean("yes")` gives `false` without an error.
- Narrowing, for example `BigDecimal` to `int`.
- A number format, and names for the texts of enum constants.
- Forms for `java.time` types. They keep `format`.

## Capabilities

### New Capabilities

- `text-conversion`: the conversion of a type to a text and from a text, the built-in types, the form that a third party adds, and which route wins.

### Modified Capabilities

- `type-conversion`: numbers feed `BigInteger` and `BigDecimal`, and a text is not widened in place of its own conversion.
- `constant-values`: the types that have a literal, and their checks.
- `default-values`: a default for a type with a form is a literal.
- `plan-extraction`: a built-in strategy can have a partial rule.
- `enum-conversion`: a text feeds an enum.
- `expansion-strategy-spi`: `TextForm` replaces `LiteralCoercion`.
- `test-double-conventions` and `method-shape-analysis`: their examples name `LiteralCoercion`.
- `behaviour-matrix`: rows for the new conversions.
- `user-manual`: a page for the conversions of texts and numbers.

## Impact

- `spi`: `TextForm` is new, `LiteralCoercion` is removed, and `ResolveCtx` and `Weights` get additions.
- `strategies-builtin`: the forms, one strategy for texts and one for numbers. `ConstantValue` and `NullnessCrossing` read the forms.
- `strategies-builtin` also changes `WidenPrimitive` (design, "Corrections after the verification").
- `processor`: it loads the forms and gives them to the strategies. The search, the costs and the code generation do not change.
- Mappers that did not compile because of a missing conversion can compile now. If a source property changes from `long` to `String`, a mapper can still compile and fail at runtime.
- There is no new dependency.
