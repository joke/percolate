# Spec Delta

## MODIFIED Requirements

### Requirement: PrimitiveWrapperConversion built-in (boxing and unboxing)

The `percolate-strategies-builtin` module SHALL ship a public final class `PrimitiveWrapperConversion` registered via `@AutoService(Extension.class)`. It SHALL decide solely from the type of `goal.target()` and emit a single unary `Rule` (label `<from>→<to>` via the glyph arrow) whose one `from` premise names the type the engine must answer.

- When the target type is a primitive wrapper `W` (`Integer`, `Long`, `Short`, `Byte`, `Character`, `Boolean`, `Double`, `Float`), it SHALL emit a rule with premise type `ctx.types().unboxedType(W)`, weight `Weights.STEP`, and codegen rendering `W.valueOf(<input>)` (**boxing**, JLS 5.1.7).
- When the target type is a primitive `p` that has a wrapper, it SHALL emit a rule with premise type `ctx.types().boxedClass(p).asType()`, weight `Weights.STEP`, and codegen rendering `<input>.<p>Value()` (e.g. `intValue()`, `charValue()`) (**unboxing**, JLS 5.1.8).
- Otherwise it SHALL emit nothing.

#### Scenario: boxing a primitive to its wrapper
- **WHEN** `PrimitiveWrapperConversion` is offered a demand whose target type is `Integer`
- **THEN** it emits exactly one `Rule`
- **AND** the rule's single premise type is `int`
- **AND** the spec's output type is `Integer`
- **AND** the spec's weight is `Weights.STEP`

#### Scenario: unboxing a wrapper to its primitive
- **WHEN** `PrimitiveWrapperConversion` is offered a demand whose target type is `int`
- **THEN** it emits exactly one `Rule`
- **AND** the rule's single premise type is `Integer`
- **AND** the spec's output type is `int`

#### Scenario: no spec for a non-wrapper, non-primitive target
- **WHEN** `PrimitiveWrapperConversion` is offered a demand whose target type is `String`
- **THEN** it emits an empty `Stream`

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

### Requirement: Conversion strategies register via ServiceLoader

`PrimitiveWrapperConversion` and `WidenPrimitive` SHALL each be annotated `@AutoService(Extension.class)` and SHALL be discoverable through the standard `ServiceLoader<Extension>` lookup alongside the other built-ins, with no kind-ordering.

#### Scenario: both conversion strategies are service-loadable
- **WHEN** `ServiceLoader.load(Extension.class)` is enumerated on the strategies-builtin classpath
- **THEN** instances of `PrimitiveWrapperConversion` and `WidenPrimitive` are present
