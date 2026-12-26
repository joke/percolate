# Proposal

## Why

A mapper method sees only the declared type of its source. If `AnimalView map(Animal animal)` gets a `Dog`, the data of the `Dog` is lost, and nothing reports this. If the target is abstract, percolate cannot create it, and the author must write a `default` method with an `instanceof` chain. This is the last feature of the original roadmap that does not exist.

## What Changes

- The new repeatable annotation `@MapSubtype(source = DogDto.class, target = Dog.class)` declares one branch of a mapper method. For a source of this subtype, percolate maps to the declared target type.
- Each branch is a usual mapping: percolate uses the same rules as for each other pair of types. In most cases it calls the method that the author declared for the pair.
- If a value can arrive that no branch covers, the author must declare the "otherwise": the `@Map` lines of the same method, or `@Map(source = "pet", using = "unknown")`. Without it, the mapper does not compile. There is no option that generates a `throw` for a value that is not covered.
- If the source type is sealed and the branches cover each subtype, no "otherwise" is necessary. If one is missing, the error names it.
- The generated code uses the best form of the source level: a `switch` over types for Java 21 and later, `instanceof` with a variable for Java 16 to 20, and `instanceof` with a cast for Java 11 to 15. `percolate.switch.style=classic` prevents the `switch`.
- **BREAKING** (SPI): `DirectiveSink` gets an abstract method for a branch. Only a class that implements this interface must change. `Rule.Kind` and `Premise.Kind` get new constants.

Not in this change: percolate does not find the subtypes of a sealed type itself, the author lists them. This can follow later without a break, because such a mapper does not compile today.

## Capabilities

### New Capabilities

- `subtype-mapping`: the declaration of branches, their order, the "otherwise", sealed types, null, the generated forms and the errors.

### Modified Capabilities

- `mapping-structure`: declared branches come before the cases of the types.
- `conversion-goals`: declared children can be the "otherwise" of branches.
- `explicit-conversion-method`: a named method for the return value can be the "otherwise" of branches.
- `directive-reading`: the list of built-in readers and the entries of the sink. Both texts are also corrected, because they do not name `@Unset` and `using`.
- `expansion-strategy-spi`: a rule can have branches, and a strategy can ask which subtypes a sealed type permits.
- `code-generation`: a rule with branches renders one body for each branch.
- `behaviour-matrix`: rows for subtypes.
- `user-manual`: a page for subtypes.

## Impact

- `annotations`: `@MapSubtype` and its container.
- `spi`: `DirectiveSink`, `Goal`, `Rule`, `Premise`, `ResolveCtx`, a new code type for branches.
- `strategies-builtin`: a reader and a strategy; the reading of `percolate.switch.style` is shared with the enum conversion.
- `processor`: the binding tree, the structure of a mapping, the plan, the generated bodies, the texts of errors.
- Mappers without `@MapSubtype` do not change. There is no new dependency.
