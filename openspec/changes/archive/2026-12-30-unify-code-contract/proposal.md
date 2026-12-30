# Proposal

> Planned after `split-extension-roles`, and written against its result.

## Why

An extension writes generated code through one of five interfaces: `OperationCodegen`, `BodyCodegen`, `ScopeCodegen`, `EntryCodegen` and `BranchCodegen`. Each has different abilities: only some can ask for a free name, use a member of the generated class or see the source version. This already causes code that does not compile:

- `Mono<Set<String>> map(Flux<Integer> collected)`: `CollectList` writes the fixed name `collected`, because a `ScopeCodegen` cannot ask for a free one.
- `Mono<Optional<Box<String>>> map(Mono<String> value)` with an own container `Box` that is created as `new BoxImpl<>(value)`: the engine adds the necessary cast only for `List`, `Set` and other types that it knows by name.
- A rule with the kind `EACH`, a premise for each element and an `OperationCodegen` compiles, and then fails with a `ClassCastException`.

## What Changes

**This is a shift in the architecture of the SPI.** There is one contract for generated code, for rules, reads, containers and text forms. The rule "the engine makes no choice about generated code" stays.

- **BREAKING** `Codegen` replaces the five interfaces. It has one method, `render(CodeContext)`. The context gives the value of a premise, the body of a lambda or of a branch, a free name, a requested member, the declaration of a local variable and the source version. Each code can use all of this.
- **BREAKING** `Rule.of` makes each rule. `Rule.statements`, `mapping`, `entries` and `branching` are removed.
- Code states its form: an expression, an expression whose type the compiler finds only from its place, or statements. The engine adds a cast for the second form, for a built-in container and for one of a third party. The list of collections in `ExpressionTypes` is removed.
- **BREAKING** An operation of a container gives its code, and gets no value for it: `close(intermediate, target, ctx)` in place of `close(intermediate, elements, target, ctx)`. A text form does the same for `toText` and `fromText`. So the question "can you do this?" needs no value. Today percolate calls the operation with an empty `CodeBlock` at 11 places, and the Javadoc forbids an answer that depends on the value.
- **BREAKING** Each premise of a rule has a name of its own. `Premise.branch` gets a name. Two equal names are an error that names the step.
- Code that asks for a premise that its rule does not have gives an error that names the step and its premises.

Not in this change:

- The `OptionalContainer` that `PresentValue` knows by its class.
- The literal of a text form. Its text is known, so it stays a `CodeBlock`.
- Who decides that a conversion or a text form is used (`move-shared-decisions-into-engine`).
- The type queries of `ResolveCtx` (`narrow-type-seam`).

## Capabilities

### New Capabilities

- `generated-code-contract`: what the code of an extension can ask for, which form it states, how the engine makes an expression of the declared type from it, and what is an error.

### Modified Capabilities

- `expansion-strategy-spi`: the requirements for `OperationCodegen`, `BodyCodegen` and the code for branches go to `generated-code-contract`. The premises of a rule have different names.
- `container-codegen-spi`: an operation of a container gives code, or says that it does not exist.
- `code-generation`: a step renders with the one contract.
- `text-conversion`: a direction of a text form is code that exists or not.
- `builder-assembly`, `setter-assembly`, `ambient-parameters`: only the names of the old interfaces change.
- `user-manual`: a part about the code of an extension.

## Impact

- `spi`: 13 types become 3 (`Codegen`, `CodeContext`, `Body`). `Rule`, `Premise`, `Read`, `ConversionStep`, `Sequence`, `Presence` and `TextForm` change.
- `processor`: the renderers in `internal/stages/generate`. `BranchStatements`, `EntryExpression` and four context classes are removed.
- `strategies-builtin`, `reactor`, `reactor-blocking`: each class that writes code. About 50 test files name the old types.
- Generated code: the examples of the manual do not change. Only code with one of the errors above changes.
- Extensions of a third party must change their code. The migration page shows each form before and after.
