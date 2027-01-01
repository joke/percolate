# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on is commit `585bc5b8`.

`SharedSignatures.directives` writes what the readers found at a declaration as one text without positions. `haveEqualDirectives` compares these texts. For a `DirectiveInput`, the text contains the key, the value and the members. It does not contain the slot and the reversal:

```mermaid
flowchart LR
    R1[Readers at I1.map] --> T1["directives(I1.map)"]
    R2[Readers at I2.map] --> T2["directives(I2.map)"]
    T1 --> C{Equal?}
    T2 --> C
    C -- no --> E["Error: two supertypes with<br/>different mapping declarations"]
    C -- yes --> S["satisfyingAll: the first one<br/>by the name of its type"]
    S --> D[ReverseDerivation reads the reversal]
```

So `ReverseDerivation` reads a fact that the comparison did not see.

This change is no shift in the architecture.

## Goals / Non-Goals

**Goals:**

- Each fact of a declaration that a later stage reads is a part of the comparison.

**Non-Goals:**

- No comparison of positions.

## Decisions

### D1: One text for a `DirectiveInput`

`texts` (options) and `branchTexts` (branches) write the same parts of a `DirectiveInput` today, each one by itself. A new method `inputText(DirectiveInput)` replaces these parts and adds the slot and the reversal. `reversalText(Reversal)` writes the reason, the slot and the replacement. The replacement is a `DirectiveInput`, so `reversalText` uses `inputText` again. This ends, because the values are immutable and a replacement exists before its statement.

| Statement | Result of the comparison |
|---|---|
| Both have the same replacement, or both are dropped | equal |
| The replacements are different | different |
| One is dropped, and the other one has no statement | different: the second one is an error in a reverse |
| The reasons are different | different |

In the text, each string that a reader chooses (key, value, member, slot, reason) is in quotes, with `\` before a quote or a backslash in it. An absent value, statement, reason or replacement is `-`, and a statement is in parentheses. So no two different inputs have the same text, and a dropped input `(- "" -)` differs from no statement `-`.

*Alternative: `equals` of `DirectiveInput`.* It contains the position, which is always different for two declarations. Rejected.

### D2: The comparison does not ask for a `@Reverse`

Percolate compares the statements also if no method of the mapper is a reverse. So the rule is the same as for each other declaration, and a later `@Reverse` does not change which declarations are equal.

*Alternative: compare the statements only for the first method of a reverse.* `ReverseDerivation` has only one declaration at that point, so the discovery would have to keep all of them. This is more structure for a very rare case. Rejected.

### D3: A rejection is a part of the comparison

`DiscoverMappingsStage` reports the rejections of the one declaration that percolate takes. A declaration with only a rejection, for example an `@Unmapped` without a level, had the same text as a declaration without annotations. So the name of the supertype decided if the error appeared. `directives` now writes the message of each rejection, without its position. This is the existing requirement "One method from two super-types is one method" of `mapper-discovery`, so no new requirement is necessary.

**Not covered:** a mark such as `@Unmodifiable` on the result or on a parameter in only one of the declarations. No reader finds it: it is a part of the type, such as the nullness, and the rule for the declaration that satisfies all does not look at it. The name of the supertype decides it. This needs a decision about that rule, and it is not in this change.

## Risks / Trade-offs

- [A mapper without a `@Reverse` that compiles today gets an error, for example with the two interfaces of the proposal] → It needs the same method in two supertypes, one of them with a type variable as its source, and both with `@MapEnum`. The error gives the solution: declare the method in the mapper.
- [The author sees two equal annotations, and the error says "different mapping declarations"] → Accepted for this rare case. The migration page names it.
- [After the error, the author can also see an error of a `@Reverse` for the same method] → After a conflict, percolate continues with the first declaration in the `extends` clause, as before this change. The first error states the cause.
- [A new field of `DirectiveInput` is forgotten again] → `inputText` is now the only place for both kinds.
