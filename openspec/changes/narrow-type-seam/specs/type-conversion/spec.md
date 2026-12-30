# Spec Delta

## MODIFIED Requirements

### Requirement: PrimitiveWrapperConversion built-in (boxing and unboxing)

The `percolate-strategies-builtin` module SHALL ship a public final class `PrimitiveWrapperConversion` registered via `@AutoService(Extension.class)`. It SHALL decide solely from the type of `goal.target()` and emit a single unary `Rule` (label `<from>→<to>` via the glyph arrow) whose one `from` premise names the type the engine must answer.

- When the target type is a primitive wrapper `W` (`Integer`, `Long`, `Short`, `Byte`, `Character`, `Boolean`, `Double`, `Float`), it SHALL emit a rule with the primitive type of `W` as its premise type, weight `Weights.STEP`, and codegen rendering `W.valueOf(<input>)` (**boxing**, JLS 5.1.7).
- When the target type is a primitive `p` that has a wrapper, it SHALL emit a rule with the wrapper type of `p` as its premise type, weight `Weights.STEP`, and codegen rendering `<input>.<p>Value()` (e.g. `intValue()`, `charValue()`) (**unboxing**, JLS 5.1.8).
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
