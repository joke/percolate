# Proposal

> The lowest priority of the changes for the SPI. It breaks nothing, so it can also come after 2.0.0. Decide before the implementation if it is necessary: no user has asked for it, and for the built-in annotations the errors of today are correct.

## Why

A reader states for each option what it becomes in a reverse method, with `DirectiveInput.withReversal`. A branch is a `DirectiveInput`, too, so a reader can state it there. But the engine does not read this statement: it refuses each branch, and a third-party reader gets no message that its statement has no effect.

The errors also name annotations that the author possibly did not write. `ReverseDerivation` names `@MapSubtype` for each branch, and `FillReversal` names `@MapAll` for each mapping of equal names over a second object.

## What Changes

- The engine reads the statement of a branch, as it does for an option: the reverse method gets a replacement, or nothing, or the compilation fails with the reason of the reader.
- A branch without a statement is still an error. The error names no annotation.
- The reader of `@MapSubtype` states the reason that the engine contains today.
- The error for a mapping of equal names over a second object says what cannot be reversed, and names no annotation.
- The result for `@MapSubtype` and `@MapAll(over)` does not change: both still have no reverse. Only the texts of the errors change.

Not in this change:

- A new method or a new parameter in the SPI. `DirectiveInput` has the statement already, and the engine can decide by itself that a mapping from two objects has no reverse.
- A reverse for `@MapSubtype`. This would be a feature of its own.
- Other texts of the engine that name `@Map`, `@MapAll` or a different annotation. They are correct as long as nobody replaces these annotations.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `directive-reading`: a reader states what a branch becomes in a reverse.
- `reverse-mapping`: the reason for a branch without a reverse comes from its reader.
- `user-manual`: the page for authors says that the statement also applies to a branch.

## Impact

- `processor`: `ReverseDerivation`, `FillReversal`, `Derived`, and one new class for the branches.
- `strategies-builtin`: the reader of `@MapSubtype`, and a fixture of a third-party reader.
- `spi`: only the Javadoc of `Reversal` and `DirectiveSink.branch`.
- The page for authors.
