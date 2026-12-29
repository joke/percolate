# Proposal

> Planned after `split-extension-roles` and `unify-code-contract`, and written against their results.

## Why

The guide says that a strategy never decides if its rule is used. Some built-in strategies do it, with helpers that a third party cannot use. So the same conversion behaves differently if a third party writes it, and one decision has several copies.

## What Changes

**This is a shift in the architecture.** Four decisions move from strategies into the engine. Each one is a rule about all extensions, and not a rule of one extension. The engine still knows no extension by its name, and makes no choice about generated code.

- **BREAKING (behaviour)** A method of the author for a pair of types excludes each conversion for this pair, also if the method cannot be used because of its nullness. Today only the conversions of texts and of big numbers follow this rule. An enum, a date, a box, a widened number and a conversion of a third party follow it now too. The author gets an error, and not a second route without a message.
- The new annotation `@OnlyByName` hides a method from each search by types. Percolate then calls it only if a `using` names it. It is the way out if a general method, such as `@Nullable Long find(Object key)`, excludes a conversion that the author wants. The error of the first rule proposes it.
- **BREAKING** `ResolveCtx.textForm(type)` gives the one text form of a type. If there are two, percolate refuses the mapping and names both. `textForms()` and `textFormsOf(type)` are removed.
- If a type has two text forms, percolate does not read the text as a different type and convert the result. Today `WidenPrimitive` contains this exception for a numeric type.
- The engine alone explains that a source can be absent and the target cannot, and that a type argument has a different nullness. A strategy needs no code for it.
- **BREAKING** A reader declares the ambient parameters of each method that percolate can call, through `readCallable`. `DirectiveSink.scopeInput` moves there. A strategy for calls gets the parameters from percolate and reads no annotation. So an annotation of a third party for ambient values also works on a method that is called.

Not in this change:

- `MapEnumDirectiveReader` continues to read `@Ambient`, to find the source enum for the reverse of a `@MapEnum`. Only an ambient parameter with an annotation of a third party and an enum type is affected. This belongs to the work on the reverse of a declaration (`reverse-branches-and-fills`).
- The order of the cases in `mapping-structure`, and the weights.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `mapping-structure`: a method of the author for a pair excludes each conversion of this pair.
- `text-conversion`: the general rule replaces the one for texts and big numbers, and two forms exclude a detour.
- `type-conversion`: `WidenPrimitive` has no exception for a text.
- `expansion-strategy-spi`: percolate gives the one text form of a type, and the parameters of a method that can be called.
- `explicit-conversion-method`: a method that percolate calls only by its name.
- `callable-method-discovery`: the query by type leaves out such a method.
- `directive-reading`: a reader declares facts about each method that percolate can call, in a method of its own. There is one more built-in reader.
- `ambient-parameters`: only a reader reads `@Ambient` for a call.
- `nullability`: the engine explains a null contradiction.
- `user-manual`: the page for authors, the page about conversion methods and the migration page.

## Impact

- `annotations`: the new annotation `@OnlyByName`.
- `processor`: the case for chains of conversions, the component that asks the strategies, the check of results, and the discovery of callable methods.
- `spi`: `ResolveCtx`, `MethodCandidate`, `DirectiveReader`, `DirectiveSink`, and the new types `CallableSink` and `CallParameter`.
- `strategies-builtin`: `AuthorMethods` and `FormChoice` are removed. `WidenPrimitive`, `TextConversion`, `BigNumberConversion`, `ConstantValue`, `NullnessCrossing`, `MethodCallBridge` and `AmbientDirectiveReader` become smaller.
- A mapper can fail to compile that compiled before: if it has a `@Nullable` method for a pair that a conversion silently handled. The migration page shows it, with `@OnlyByName` as one solution.
