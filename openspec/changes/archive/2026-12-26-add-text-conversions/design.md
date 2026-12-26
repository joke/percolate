# Design

## Context

See `proposal.md` for the reason and `specs/text-conversion` for the behaviour. These facts of the present code shape the design:

- A container has one class for each type (`Container`). `ProcessorModule` loads them, and the strategies read them through `ResolveCtx.containers()`.
- `LiteralCoercion` is a static class of the SPI with a fixed list of types. `ConstantValue` and `NullnessCrossing` call it. For a type without a literal, `NullnessCrossing` gives the text of the default to the search as a `String` source.
- `ChainCase` permits a built-in conversion from a `String` only as the first step of a chain. `Structure` permits no conversion of a value to a text that a method then reads. So no text connects two types.
- The source of a goal stays the same in all steps of a chain. Only the target changes.
- A method for the pair, or a method that fits as in Java, is selected before the costs are compared (cases 2 and 5 of `Structure`). Costs decide only between chains (case 9).
- `Rule.isPartial()` and the totality in `Cost` exist, but no built-in strategy uses them.

This design is not prototyped. Certainty: high for D1, D2, D5 and D6, medium-high for D3, D4 and D7. The behaviour of the JDK in D4 was checked with a small program on JDK 25, not on JDK 11.

## Goals / Non-Goals

**Goals:**
- All facts about the text of a type are in one class, and a third party can write such a class.
- A mapper that compiles before this change keeps its routes.

**Non-Goals:**
- An option that switches the conversions off.
- A new kind of rule, goal or cost.

## Architecture

**There is no shift in the architecture.** `TextForm` is a second role of the SPI beside `Container`, with the same way of loading. The engine loads the forms and does not read them. The conversions are ordinary strategies.

**There is a change of policy.** Until now, a generated mapper throws for a wrong value only if the author declared it, for example with a `format`. A conversion from a text now throws without a declaration. The author of this project decided this.

```mermaid
flowchart TD
  F["TextForm classes<br/>UUID, enum, numbers, third party"] -->|ServiceLoader| P["ProcessorModule"]
  P --> C["ResolveCtx.textForms()"]
  C --> T["TextConversion<br/>to and from a text"]
  C --> K["ConstantValue<br/>constant"]
  C --> N["NullnessCrossing<br/>defaultValue"]
  T --> R["rules, as from each strategy"]
  K --> R
  N --> R
```

What `TextConversion` offers for a goal:

```mermaid
flowchart TD
  G["goal: source to target"] --> S{"target is String?"}
  S -->|yes| A{"form for the source<br/>with toText?"}
  A -->|yes| B["rule: to text, total"]
  A -->|no| Z["nothing"]
  S -->|no| D{"source is String, and form<br/>for the target with fromText?"}
  D -->|yes| E["rule: from text, partial"]
  D -->|no| Z
```

## Decisions

### D1. One interface with three questions

```java
public interface TextForm {
    boolean matches(TypeMirror type, ResolveCtx ctx);

    Optional<CodeBlock> literal(String text, TypeMirror type, ResolveCtx ctx);

    default Optional<CodeBlock> toText(CodeBlock value, TypeMirror type) { return Optional.empty(); }

    default Optional<CodeBlock> fromText(CodeBlock text, TypeMirror type) { return Optional.empty(); }
}
```

- `literal` is abstract. An empty answer means that the text is not a value of the type. A type without literals has no form. An author who cannot check a text during the compilation returns the code of `fromText` for it, and thus decides this explicitly.
- Whether `toText` and `fromText` give an answer must not depend on the code that they get. `TextConversion` asks them one time to decide if it offers a rule. `Presence.withDefault` has the same contract.
- The code of `toText` never throws. The code of both throws no checked exception.

Alternative: only strategies, one for each type. Rejected: `constant` and `defaultValue` would stay closed for a third party, and each class would repeat the selection of the direction.

Alternative: three interfaces. Rejected: the three answers belong together. If they disagree, `constant = "5"` and the text `"5"` give different values.

### D2. `LiteralCoercion` becomes the forms

Its code moves to the forms in `strategies-builtin`, and the class is removed. Two lists of literals would be able to disagree. The forms are: `StringText`, `PrimitiveText` (the eight primitives and their wrappers), `BigIntegerText`, `BigDecimalText`, `EnumText`, `UuidText`, `UriText` and `LocaleText`.

The example `LiteralValue` of the manual uses the class. It reads the forms instead.

### D3. A conversion is offered only for the source of the goal

`TextConversion` offers a rule to a text only if the source of the goal has the form, and a rule from a text only if the source is a `String`. It uses the source of the goal and not each type that can be a step.

- A constant has no source, so the strategy cannot make a second route from the text of the `constant`.
- The search does not get a goal for each type that has a form. This limits the compile time.
- `char` to `String` can never go through `int`, and `float` can never go through `double`.

The cost: `A` to `String` is refused if only `Status of(A)` exists. The author adds a method for the pair, or names the method with `using`. The other direction works: `String` to `Money` can use `Money of(int)`, because the source is the text.

### D4. The code for each type

| Type | To a text | From a text | Literal |
|---|---|---|---|
| `boolean`, `char` | `String.valueOf` | none | as today |
| other primitives and wrappers | `String.valueOf` | `Integer.parseInt`, `Integer.valueOf`, ... | as today |
| `BigInteger`, `BigDecimal` | `toString()` | the constructor | the constructor, checked |
| enum | `name()` | `valueOf` | the constant itself |
| `UUID` | `toString()` | `UUID.fromString` | `UUID.fromString`, checked |
| `URI` | `toString()` | `URI.create` | `URI.create`, checked |
| `Locale` | `toLanguageTag()` | `new Locale.Builder().setLanguageTag(...).build()` | the same code, checked |

- `Locale.forLanguageTag("de_DE")` gives an empty locale without an error, so it is not used. The builder throws. Of the 1158 locales of JDK 25, only `no_NO_NY` becomes a different locale on the way to a text and back.
- `toString()` of an enum can be overridden, so `name()` is used.
- `BigDecimal.toPlainString()` loses the scale of `1E+3`, so `toString()` is used.
- A literal is checked with the same method of the JDK that the generated code calls.

### D5. The routes of the author win

Each rule of this change gets the new weight `Weights.LAST_RESORT`, which is 30 steps. `EXPENSIVE` is not sufficient: a chain of an unboxing and two methods costs as much. A rule from a text is also `partial`, so each total route wins, whatever it costs.

Together, a mapper that compiles today gets no different route and no new ambiguity. This holds for chains of fewer than 30 steps. There is one exception for a new ambiguity, with `using`: see "Corrections during the implementation".

Alternative: a new component of the cost, "written by the author". Rejected: it changes the order of all present routes.

### D6. Two forms for one type are an error

If two forms match a type, a strategy that needs one refuses and names both classes. The refusal has an effect only if no other route exists, as each refusal. A type that no mapper uses causes no error. The order of the processor path never decides.

The lookup is one method, `ResolveCtx.textFormsOf(type)`. A small class of `strategies-builtin` makes the refusal from its result, so that the three strategies use the same text.

Alternative: the form of a third party replaces the built-in one. Rejected: the result would depend on the processor path. An author who wants a different text for a `Locale` writes a method.

### D7. The steps of the numbers

A new strategy `BigNumberConversion` has these steps. `WidenPrimitive` and `PrimitiveWrapperConversion` do the rest of a chain.

| Target | Source | Code | Partial |
|---|---|---|---|
| `BigInteger` | `long` | `BigInteger.valueOf` | no |
| `BigDecimal` | `long` | `BigDecimal.valueOf` | no |
| `BigDecimal` | `BigInteger` | the constructor | no |
| `BigDecimal` | `double` | `BigDecimal.valueOf` | yes: NaN and infinity throw |
| `BigDecimal` | `float` | `new BigDecimal(Float.toString(...))` | yes: NaN and infinity throw |

- An `int` goes through `long` and not through `double`, because that route is total.
- A `float` has its own step. Through `double`, `0.1f` becomes `0.10000000149011612`. The direct step has the same number of partial rules and a lower weight.
- A step from a `double` or a `float` gives a partial rule. See "Corrections after the verification".

## Corrections during the implementation

- **D1:** `toText` and `fromText` also get the `ResolveCtx`: `toText(value, type, ctx)` and `fromText(text, type, ctx)`.
  A `TypeMirror` is opaque for a strategy, so a form cannot ask the mirror, for example for the name of an enum.
- **D2:** `constant` changes too, not only `defaultValue`. Before this change, `constant` for an enum or a `BigDecimal`
  called a method of the mapper that takes a `String`. Now the text is a literal. The specs already say this. The
  migration page names both.
- **D5:** "A mapper that compiles today gets no different route" has the exception of D2. A mapping that failed because
  a method cannot be called, or because its result can be null, now compiles with a built-in conversion.
- **D5, an exception:** with `using`, cost does not select between methods of one name. A parameter that is only
  reachable through a new conversion can thus make such a binding ambiguous, which compiled before. Example:
  `f(int)` and `f(Name)` with `Name name(String)`, and a `String` source. A strategy cannot know that it is asked for
  the parameter of a named method, so this needs a change of the engine (`NamedCase`). It is not part of this change.
  The manual and the migration page name it.
- **D5, a consequence:** a method of the author for a different pair can be a part of a route. With
  `int parse(String s)`, a `String` for a `long` calls `parse` and widens the result.
- **D7:** a `char` also feeds `BigInteger` and `BigDecimal`, because it reaches `long`.
- A form for a type of a third party compares the name of the type. `ResolveCtx.isType` looks the name up, and javac
  then reads a source file with this name, if the class path has one.

## Risks / Trade-offs

- [A wrong text throws at runtime, and the compiler gives no warning] → The manual says it in the first paragraph of the page. An author who needs a check writes a method for the pair, which always wins.
- [A source property changes its type to `String`, and the mapper still compiles, also with `@MapAll`] → This is the cost of a conversion without a declaration. The pages for `@MapAll` and for texts say it.
- [A `defaultValue` does not replace a wrong or an empty text] → A default is for an absent value only. The manual shows this case.
- [A default for a `BigDecimal` or an enum does not go through the method of the author any more] → A text that is no literal is a compile error. A text that is one can change its value if the method does more than parse. The migration page names it.
- [Tests and examples use `UUID` to `String` or a text for an enum as a missing conversion] → They get a type without a form. A matrix row that changes from "refused" to a value is examined and not only updated.
- [A text of `Double.parseDouble` can lose digits or become infinite] → This is the behaviour of Java. The manual names `BigDecimal` for exact values.
- [A malformed `Locale`, made with the old constructor, gives the text `und`] → Rare, and it does not throw.

## Migration Plan

- An author with a `defaultValue` for one of the new types writes a literal, or uses a method that accepts `null`.
- A strategy that calls `LiteralCoercion.coerce(text, type)` asks `ctx.textFormsOf(type)` and calls `literal`.
- To go back for one pair, add a method for this pair to the mapper.

## Corrections after the verification

- **D7, only a source that is a number:** `BigNumberConversion` offers its steps only if the source of the goal is a
  numeric primitive, `char`, one of their wrappers, or `BigInteger`. Before, a `String` for a `BigDecimal` went
  through an unrelated `int parse(String s)` and `long`, so "12.50" failed. This is the principle of D3. The strategy
  needs the source, so it implements `ExpansionStrategy` directly. `Conversion.Step` has no `partial` any more,
  because no strategy uses it.
- **D5, a method for the pair is not replaced:** `TextConversion` and `BigNumberConversion` offer nothing if a callable
  method of the author takes the source and returns the target, when the nullness is ignored. A method that can be
  used is selected by the engine anyway. One that cannot be used gives the error from before this change. The method
  has one parameter without `@Ambient`, and it is no abstract method of the mapper. Its result is the target type or
  its box: a method that returns a `Short` is none for an `int`. The class `AuthorMethods` has this check.
- **No narrower parse:** without the direct conversion, the search parsed a narrower type and widened it. A
  `String` for a `short` became `(short) Byte.parseByte(text)`. `WidenPrimitive` now offers no widening if the source
  is a `String`, no method gives the narrower type, and either the author has a method for the pair or the target has
  two forms. It thus implements `ExpansionStrategy` directly, too.
