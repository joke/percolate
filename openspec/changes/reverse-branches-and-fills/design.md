# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on is commit `99ff83a9`.

`ReverseDerivation` derives the declarations of a reverse method from the neutral facts of its first method. One class does this for each kind of declaration:

| Declaration | Class | Who decides the reverse |
|---|---|---|
| A binding | `BindReversal` | The engine: target and source are exchanged. `using` has no reverse. |
| An option | `InputReversal` | The reader, with `DirectiveInput.getReversal()` |
| A mapping of equal names | `FillReversal` | The engine: the direction is exchanged. A second object has no reverse. |
| An ignored target | `IgnoreReversal` | The engine |
| A branch | `ReverseDerivation` itself, with one `if` | The engine: always an error |

An option and a branch are both a `DirectiveInput`: a fact that only its reader and its strategy understand. But only the option can have a reverse.

This change is no shift in the architecture. It lets the engine read a statement that the SPI already has.

## Goals / Non-Goals

**Goals:**

- A statement of a reader always has an effect.
- The engine decides the reverse only for facts that it understands itself.

**Non-Goals:**

- No change of the SPI apart from its Javadoc.
- No case where `@MapSubtype` or `over` can be reversed.

## Decisions

### D1: A class for the branches reads the statement

The new class `BranchReversal` in `processor.internal.stages.discover` has the same form as the other four. For each branch of the first method:

```mermaid
flowchart TD
    B[A branch of the first method] --> S{Does its reader<br/>state a reverse?}
    S -- no --> E1["Error: a branch has no reverse"]
    S -- refused --> E2["Error with the reason of the reader"]
    S -- dropped --> N[No branch]
    S -- replaced --> R["The replacement is a branch<br/>of the reverse method"]
```

`Derived` gets a list `branches`. `ReverseDerivation.merged` puts the derived branches after the own ones. A derived branch has the position of the declaration of the reverse, as a derived option has.

The texts have the form that an option has today:

| Case | Text after the signature of the reverse method |
|---|---|
| refused | `a branch of 'to(m.Pet)' has no reverse: <reason>` |
| no statement | `a branch of 'to(m.Pet)' has no reverse. Declare the mapping of this method itself` |

Two branches often have the same reason, so equal texts appear one time. Today there is also one error for all branches.

*Alternative: put the branches into `InputReversal`.* An option belongs to a target and a branch does not, and the rules for own options do not apply (see D2). Rejected.

### D2: An own branch does not replace the statement of a derived one

For an option, an own one with the same key and slot wins. For a branch, each statement applies. So a reverse method with its own `@MapSubtype` is still an error if its first method has a `@MapSubtype`, as today.

The Javadoc of `Reversal` says that an own input wins. It gets the sentence that this does not apply to a branch.

*Alternative: an own branch for the same slot wins, as for an option.* The author could then write the `@MapSubtype` of both methods and take all other declarations with `@Reverse`. This is useful, but it is a new feature for `@MapSubtype`: it needs a slot for each branch and a rule for a branch without an own one. It can be added later without a break. Rejected for this change.

### D3: The reader of `@MapSubtype` contains its reason

`MapSubtypeDirectiveReader.toBranch` adds `withReversal(refused("", "@MapSubtype cannot be reversed"))`. The error is then `a branch of 'to(m.Pet)' has no reverse: @MapSubtype cannot be reversed`.

### D4: The engine keeps the decision about a second object

A mapping of equal names is no opaque fact: the engine fills the properties itself, and it knows that one value cannot go back to two objects. This is the same as for `using` in `BindReversal`. So a reader states nothing, and only the text changes:

| Before | After |
|---|---|
| `'to(m.Patch)' has a @MapAll with over, which cannot be reversed` | `'to(m.Patch)' takes equal names from two objects, which cannot be reversed` |

*Alternative: a parameter `Reversal` for `DirectiveSink.bindAll`, as the first version of the proposal said.* A `Reversal` contains a `DirectiveInput` as its replacement, which is no mapping of equal names. So it would need a second type, and each reader would have to state something that the engine knows. Rejected.

## Risks / Trade-offs

- [A third-party reader has stated a reverse for a branch, and it gets an effect now] → The statement says exactly this. It had no effect before, so nobody can depend on it.
- [The new text for `over` is less direct than the name `@MapAll`] → It stands at the declaration of the reverse and names the first method, where the author finds the `@MapAll`. The manual names `over` in the list of what cannot be reversed.
- [The benefit is small] → The change is small, too, and it can wait until after 2.0.0 or until an author asks for it.

## Choices made during the implementation

- The fixture is `@Subcase` with the arrays `sources` and `targets`, and the members `reverse` and `reason`. One annotation is enough for several branches, so the fixture needs no container annotation.
- `BranchReversal` keeps each replacement, also equal ones. Only equal error texts appear one time.
- The Javadoc of `DirectiveInput.slot` also said that an own input of the reverse method replaces a derived one. It now says "own option", because this is not true for a branch.
- The order "after its own branches" is verified with generated code: the reverse method gives the same code as a hand-written method with the branches in this order.
- The tests of task 1.2 are in one commit with tasks 1.3 and 1.4. The build is not green without the reason of `@MapSubtype`.
- Task 2.2 names one text of `BindReversal` with the name of an annotation. There is a second one: the text for two lines that set the same target also proposes a `@Map`. It is not changed, because the proposal leaves the other texts that name `@Map` out of this change.
- The verification found that the manual page `reverse-mapping.adoc` did not name a branch of a third-party annotation in its list of what cannot be reversed. The list names it now.
- The Javadoc of `spi` uses "input" for each `DirectiveInput`, "option" for an input of `DirectiveSink.input` and "branch" for an input of `DirectiveSink.branch`. The class Javadoc of `DirectiveInput` defines the words.
- A compile test fixes the position of a replaced branch: an error of the strategy about it stands at the declaration of the reverse.
