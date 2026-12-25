# Design

**Warning: this change replaces the central architecture.** The principles stay: the engine is target-driven, strategies decide only from their question, strategies are found by `ServiceLoader`, refusals are data, and one algorithm selects by cost.

## Context

- The prototype is `REVIEW-2.0.0/prototype-1-goals.patch`, against `c4a9f1b7`. Its report is `REVIEW-2.0.0/notes/p1-prototype.md`. Use it as a source of ideas and tests, not as code to merge: it has no unit specs, and PMD and the architecture rules did not run on it.
- The old and the new engine cannot share strategies. A step with both engines in production is thus not possible.
- All artifacts stay at Java 11 (decision of 2026-12-25). Records and sealed types are not available, so the value types use Lombok.

## Goals / Non-Goals

**Goals:**
- One question that depends only on its source, its target, its options and the ambient values in scope.
- The same generated code as before, so the existing tests prove the replacement.

**Non-Goals:**
- The structure rule, a new kind of container, and the removal of weights: `structure-by-type`.
- Better texts for names and paths: `binding-tree`.
- Several functions for one rule, for example for `Map<K, V>`. The premises permit it, but nothing uses it now.
- A test kit for authors of strategies, and options that disable a strategy.

## Decisions

### D1. Goal, rule and premise

```mermaid
flowchart TD
    G["goal: List&lt;A&gt; => Set&lt;C&gt;"] --> R1["rule: collect"]
    G --> R2["rule: a method of the author"]
    R1 --> P1["premise: the same source => Stream&lt;C&gt;"]
    R2 --> P2["premise: the same source => List&lt;A&gt;"]
```

A goal is an OR node: one of its rules is sufficient. A rule is an AND node: it needs all its premises.

| Premise | Meaning |
|---|---|
| same source to `X` | the source of the goal becomes `X` |
| source as it is | the source itself, only if it fits |
| each `A` to `B` | a function for one element |
| present `A` to `B` | a function for the present value of a source that can be absent |
| named `key` | an ambient value |
| member `name` | a declared child of the target, with its own source |

A strategy writes concrete types, because it knows the source. Type variables, unification and grounding are not necessary.

### D2. The key of a goal

The key is the source type, the target type, the options, the declared children and the ambient inputs. Both types contain their nullness. Three more facts are a part of the key, because the same types need a different answer:

- the source is the complete parameter of a generated method (a self-call would never end)
- the source is an element (it must not disappear)
- the goal is below a default (the default runs as early as possible)

`structure-by-type` can remove the second and the third fact. Alternative: keep them as checks outside the key. Rejected: the answer of a goal would then depend on the place that asked first.

### D3. One table and one work list for the mapper

The search has one table from goal to answer and one work list. A rule lands if all its premises are possible. The cost algorithm (Knuth 1977) stays and works on goals and rules. The solver compares costs only and knows no nullness, as decided before.

### D4. The search is finite

A premise can only name a type that is a part of a type of the goal or of a method signature, or one container level around it. The engine checks the depth of each premise. A premise that is too deep is an error that names the strategy. This ends the endless search for `class Cat extends ArrayList<Cat>`.

### D5. The place appears only in a message

A goal can have more than one place. The place of an error is calculated after the search, by a walk from the return value of the method. A refusal thus gives its text for a place, as a function.

### D6. The identity of a rule contains the strategy

Two strategies with the same label and the same types are two rules. With equal cost they are an ambiguity. Today, one of them disappears without a message.

### D7. Tests

The decision of 2026-12-25: mocks stay. A mock can have each value that a real object can have, so mocks did not hide the defects. Missing test cases did. For each unit that works with collaborators, the spec therefore contains the cases in which the answers of the collaborators have an effect on each other. We do not test each permutation.

The cases that the review found are the first list:

| Unit | Collaborators | Case |
|---|---|---|
| search | two strategies | one uses the source, the other uses the declared children |
| search | method index and strategies | a method of the author fits, and a default is declared |
| selection | goals of two methods | the cheapest rule of each one calls the other |
| code generation | rule and body | a rule gives a complete body below the root |
| identity | two strategies | the same label, types and cost |

The behaviour matrix and the integration tests cover the complete pipeline.

### D8. The proof that the behaviour stays

1. No integration spec changes, except the expectations that name a location in a dump, and one fixture with a missing accessor. These are the three failures of the prototype.
2. The behaviour matrix changes only in the three rows for `@Map` between equal types. All other rows keep their present outcome, also if it is a known difference. `structure-by-type` and later changes correct them.
3. A temporary comparison: a script compiles a fixed set of small mappers with the old jars and with the new jars, and compares the generated code. The review has such mappers. The script does not become a part of the repository.

## Risks / Trade-offs

- [Large change without an intermediate release] → The strategies are ported in one commit, the engine in the next ones. The branch can be deleted.
- [Texts of errors change] → The prototype changed 1,246 of 5,485 texts. The existing specs for texts must pass. A different place in a generic text is accepted, because `binding-tree` replaces these texts.
- [Two built-in strategies with the same label and cost become an ambiguity because of D6] → We do not know such a pair, and the prototype did not test D6. If a test finds one, stop and ask.
- [The third fact of the key (D2) has no test today] → Task 1.2 adds it before the replacement.
- [Authors of strategies must port their code] → The migration page shows one conversion, one container and one accessor before and after.
