# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec, matrix row or compile test first, and verify that it fails.

## 1. The SPI

- [x] 1.1 Add `TextForm` with Javadoc for the contract of each answer (design D1). Verify with a unit spec that both directions are empty if the author does not write them.
- [x] 1.2 Add `ResolveCtx.textForms()` and `textFormsOf(type)`, load the forms in `ProcessorModule`, and carry them through `CompileResolveCtx` and the fake contexts of the tests. Verify with unit specs for no form, one form and two forms.
- [x] 1.3 Removed after the verification: `Conversion.Step` needs no `partial` (see design).
- [x] 1.4 Add `Weights.LAST_RESORT` with Javadoc (design D5). Verify with a test of the engine that a chain of three methods and an unboxing wins over it.

## 2. The literals

- [x] 2.1 Move the literals of `LiteralCoercion` to `StringText` and `PrimitiveText`. Verify that the cases of `LiteralCoercionSpec` pass against the forms.
- [x] 2.2 Add the literals of `BigIntegerText`, `BigDecimalText`, `EnumText`, `UuidText`, `UriText` and `LocaleText` (design D4). Verify with a spec for each form with a correct and a wrong text, and that the registration spec finds all eight forms.
- [x] 2.3 Let `ConstantValue` and `NullnessCrossing` read the forms, with one shared class for "no form", "one form" and "two forms" (design D6). Verify with compile tests for a `constant` and a `defaultValue` of each type, for `"ACTIV"`, and for a default in an `Optional`.
- [x] 2.4 Remove `LiteralCoercion`, and change the example `LiteralValue`, the comments and `.claude/skills/percolate-testing-conventions/SKILL.md`. Verify that a search for `LiteralCoercion` finds only archived changes, the specs that the archive of this change corrects, and the migration page.

## 3. The conversions of texts

- [x] 3.1 Add the strategy `TextConversion` for the direction to a text (design D3). Verify with matrix rows for each type, for an enum with its own `toString()`, for a `char`, a list, a `@Nullable` value and an `Optional`.
- [x] 3.2 Add the direction from a text as a partial rule. Verify with matrix rows for each type with a correct and a wrong text, for `de_DE`, and for an empty text with a `defaultValue`.
- [x] 3.3 Add the rows for the limits: `boolean` and `char` from a text, the result of a method as a text with and without `using`, `Money of(int)` for a text, and two enums without equal names. Verify that each row passes.
- [x] 3.4 Add the rows beside methods of the author: a method for the pair, a chain of two methods with an unboxing, and a route without a parse. Verify that the methods are called.
- [x] 3.5 Add a compile test with a second form for `Locale`, in both orders of the forms, and one with a method beside it. Verify that the error names both classes, and that the method solves it.
- [x] 3.6 Examine each test that expected a missing conversion and fails now. If the test is about something else, give it a type without a form. Verify that no expectation of a value changed without a reason in the commit message.

## 4. The conversions of numbers

- [x] 4.1 Add `BigNumberConversion` with the steps of design D7. Verify with matrix rows for each numeric type and its wrapper, for the `float` 0.1, NaN, and `BigDecimal` to `int`.
- [x] 4.2 Verify with a unit spec or a dump test that an `int` for a `BigDecimal` goes through `long`, and that a `double` has the only partial step.

## Corrections after the verification

- [x] 4.3 Let `BigNumberConversion` offer its steps only for a source that is a number.
- [x] 4.4 Let `TextConversion` and `BigNumberConversion` offer nothing beside a method of the author for the pair.
- [x] 4.5 Let `WidenPrimitive` not widen a text in place of its own conversion.

## 5. Documentation

- [x] 5.1 Write the page for the conversions of texts and numbers with compiled examples, and add it to the navigation below "Conversions". Verify that the example specs and the Antora build pass.
- [x] 5.2 Add a compiled `TextForm` for an own type to the page about extensions. Verify with an example spec that a source, a target and a `constant` use it.
- [x] 5.3 Correct `map-annotation`, `map-all-annotation`, `conversion-methods`, `enum-mapping`, `defaults-and-nullness` and `structure`, and add the feature to the `README.md`. Add both breaking changes to the migration page. Verify that no page says that an enum or a `BigDecimal` has no literal.

## 6. Full verification

- [x] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 6.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for `LiteralCoercion` and for the defaults. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Correct by hand the purposes that a delta cannot change: `type-conversion` ("lossless primitive conversion strategies"), `constant-values` ("a JDK scalar type") and `default-values` ("a type without literals").
- Archive this change after verification.
