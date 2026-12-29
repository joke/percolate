# Spec Delta

## MODIFIED Requirements

### Requirement: WidenPrimitive built-in (JLS 5.1.2 widening primitive)

The `percolate-strategies-builtin` module SHALL ship a public final class `WidenPrimitive` registered via `@AutoService(Extension.class)`. When the type of `goal.target()` is a primitive `p`, it SHALL emit one unary `Rule` (label `<q>→<p>` via the glyph arrow) per strictly-narrower primitive `q` that widens to `p` under JLS 5.1.2, each with a single `from` premise of type `q`, weight `Weights.STEP`, and codegen rendering `(p) <input>`. The widening relation SHALL be exactly:

| target `p` | narrower sources `q` |
|---|---|
| `short` | byte |
| `int` | byte, short, char |
| `long` | byte, short, char, int |
| `float` | byte, short, char, int, long |
| `double` | byte, short, char, int, long, float |

`boolean` SHALL appear in no row (it has no widening). `char` SHALL be a source only (`byte`/`short` do NOT widen to `char`). The full set includes the precision-losing IEEE legs `int → float`, `long → float`, and `long → double`, matching javac's implicit-assignment behaviour.

`WidenPrimitive` SHALL read neither the source of the goal nor the methods of the author. That a text is not parsed as a narrower type is a rule of percolate (see `mapping-structure` and `text-conversion`).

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
