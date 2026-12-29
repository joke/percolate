# Proposal

> Planned after `split-extension-roles`. There is no design yet. Start with a spike, because the exact form of the contract is not proven.

## Why

An extension writes generated code through one of five interfaces: `OperationCodegen`, `BodyCodegen`, `ScopeCodegen`, `EntryCodegen` and `BranchCodegen`. Each has different abilities: only some can ask for a free name, use a member of the generated class or see the source version. This already causes code that does not compile:

- `Mono<Set<String>> map(Flux<Integer> collected)`: `CollectList` writes the fixed name `collected`, because a `ScopeCodegen` cannot ask for a free one.
- `Mono<Optional<Box<String>>> map(Mono<String> value)` with an own container `Box` that is created as `new BoxImpl<>(value)`: the engine adds the necessary cast only for `List`, `Set` and other types that it knows by name.
- A rule with the kind `EACH`, a premise for each element and an `OperationCodegen` compiles, and then fails with a `ClassCastException`.

## What Changes

- **BREAKING** One interface for generated code replaces the five interfaces and their contexts. Its one parameter gives the value of a premise, the body of a lambda or a branch, a free name, a requested member and the source version.
- The code of a rule states the type of its expression if this is not the target type. The engine adds a cast from this fact, for a built-in container and for one of a third party. The list of collections in `ExpressionTypes` is removed.
- **BREAKING** A question "can you do this?" has an answer of its own: an optional function that makes the code. Today percolate calls the operation with an empty `CodeBlock` at 11 places, and the Javadoc forbids an answer that depends on the value. This applies to `Sequence.copy`, `Presence.valueOrNull`, `Presence.withDefault`, `TextForm.toText` and `TextForm.fromText`.
- A premise and its code fit together, or the rule cannot be made.

The architecture does not change: the engine still makes no choice about generated code.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `expansion-strategy-spi`: one contract for code in place of `OperationCodegen`, `BodyCodegen`, `ScopeCodegen` and the form for branches.
- `container-codegen-spi`: optional operations of a container, and the type of its expression.
- `code-generation`: how the engine renders a step, names a variable and adds a cast.
- `text-conversion`: the optional directions of a text form.

## Impact

- `spi`: about 12 types become about 3.
- Each class that writes code, in `strategies-builtin`, `reactor` and `reactor-blocking`, and the renderers of the `processor`.
- Names in generated code can change, so the examples of the manual are generated again.
- Open for the spike: the order in which names are given, code that evaluates a value only later, and a mapping that passes its value on without a lambda.
