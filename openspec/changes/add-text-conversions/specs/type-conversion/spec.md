# Spec Delta

## ADDED Requirements

### Requirement: A number feeds BigInteger and BigDecimal

An integer type SHALL feed a `BigInteger` and a `BigDecimal`, and a `BigInteger`, a `double` and a `float` SHALL feed a `BigDecimal`. The wrapper types SHALL feed them in the same way. Only a source that is such a number SHALL be converted. A `float` SHALL give the decimal value of its own shortest text, and not that of the `double` with the same value. An infinite number and NaN SHALL cause an exception at runtime.

#### Scenario: An integer
- **WHEN** an `Integer` with the value 5 feeds a `BigDecimal`
- **THEN** the target is `5`, and the route does not use a `double`

#### Scenario: A float
- **WHEN** the `float` 0.1 feeds a `BigDecimal`
- **THEN** the target is `0.1`

#### Scenario: Not a number
- **WHEN** a `double` that is NaN feeds a `BigDecimal`
- **THEN** the mapper throws

#### Scenario: The opposite direction
- **WHEN** a `BigDecimal` feeds an `int`, and no method converts it
- **THEN** the compilation fails

#### Scenario: A text with an unrelated method
- **WHEN** a `String` with the text `12.50` feeds a `BigDecimal`, and the mapper has `int parse(String s)`
- **THEN** the target is `12.50`, and `parse` is not called

#### Scenario: A source that is no number
- **WHEN** an `A` feeds a `BigDecimal`, and the mapper has only `int value(A a)`
- **THEN** the compilation fails

## MODIFIED Requirements

### Requirement: WidenPrimitive built-in (JLS 5.1.2 widening primitive)

The `percolate-strategies-builtin` module SHALL ship a public final class `WidenPrimitive` registered via `@AutoService(ExpansionStrategy.class)`. When the type of `goal.target()` is a primitive `p`, it SHALL emit one unary `Rule` (label `<q>→<p>` via the glyph arrow) per strictly-narrower primitive `q` that widens to `p` under JLS 5.1.2, each with a single `from` premise of type `q`, weight `Weights.STEP`, and codegen rendering `(p) <input>`. The widening relation SHALL be exactly:

| target `p` | narrower sources `q` |
|---|---|
| `short` | byte |
| `int` | byte, short, char |
| `long` | byte, short, char, int |
| `float` | byte, short, char, int, long |
| `double` | byte, short, char, int, long, float |

`boolean` SHALL appear in no row (it has no widening). `char` SHALL be a source only (`byte`/`short` do NOT widen to `char`). The full set includes the precision-losing IEEE legs `int → float`, `long → float`, and `long → double`, matching javac's implicit-assignment behaviour.

A rule for `q` SHALL be left out if the source of the goal is a `String`, no method gives a `q`, and percolate has no own conversion of the text to `p`: the author has a method for the pair, or `p` has more than one form.

#### Scenario: single-step widening offers the narrower source
- **WHEN** `WidenPrimitive` is offered a demand whose target type is `long`
- **THEN** it emits one `Rule` per narrower source `byte`, `short`, `char`, and `int`
- **AND** every emitted spec has output type `long` and weight `Weights.STEP`

#### Scenario: no widening for a non-numeric or boolean target
- **WHEN** `WidenPrimitive` is offered a demand whose target type is `boolean`
- **THEN** it emits an empty `Stream`

#### Scenario: char is a one-way source
- **WHEN** `WidenPrimitive` is offered a demand whose target type is `char`
- **THEN** it emits an empty `Stream` (nothing widens to `char`)

#### Scenario: a text is not parsed as a narrower type
- **WHEN** a `String` feeds a `short`, and the mapper has `@Nullable Short parse(String s)`
- **THEN** the compilation fails, and the generated code does not parse a `byte`
