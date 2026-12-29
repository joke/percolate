# Proposal

> Planned after `split-extension-roles`. There is no design yet.

## Why

The guide says that a strategy never decides if its rule is used. Some built-in strategies do it, with helpers that a third party cannot use. So the same conversion behaves differently if a third party writes it, and one decision has several copies.

## What Changes

- The engine decides that a conversion is not used beside a method of the author for the same pair. Today `BigNumberConversion`, `TextConversion` and `WidenPrimitive` ask the helper `AuthorMethods`. A conversion of a third party gets the same rule.
- The engine decides what happens if more than one text form matches a type. Today `ConstantValue`, `TextConversion` and `NullnessCrossing` use the helper `FormChoice`, and the example `LiteralValue` of the manual must repeat it.
- The engine alone explains that a source can be `null` and the target cannot. Today `NullnessCrossing` and `ResultCheck` have nearly the same text.
- A strategy for method calls asks percolate which parameters of a method are ambient. Today `MethodCallBridge` and `AuthorMethods` read `@Ambient` themselves, so an annotation of a third party for ambient values has no effect on the method that is called.

Open questions for the design:

- Does the first rule apply to each conversion, or does a conversion state it? The three strategies differ today: `WidenPrimitive` also asks if a method gives the narrower type.
- Who reads the ambient parameters of a method of a used type? The readers see only the methods of the mapper today.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `mapping-structure`: a method of the author for a pair comes before each conversion of this pair.
- `text-conversion`, `constant-values`, `default-values`: the engine selects the text form and reports two forms.
- `type-conversion`: the exception of `WidenPrimitive`.
- `ambient-parameters`: a parameter of a called method is ambient if a reader says so.
- `nullability`: one place for the error of a null contradiction.

## Impact

- `processor`: the selection of a rule and its errors.
- `strategies-builtin`: `AuthorMethods` and `FormChoice` are removed.
- `spi`: a way to get the one text form of a type and the ambient parameters of a method.
- A third-party conversion that competes with a method of the author can lose its place. This is a change of behaviour.
