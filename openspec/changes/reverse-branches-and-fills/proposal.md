# Proposal

> A note for later, with the lowest priority of the changes for the SPI. Decide first if it is necessary: no user has asked for it, and the errors of today are correct.

## Why

A reader states for each option what it becomes in a reverse method. For a branch and for a fill with `over`, the engine decides it: `ReverseDerivation` and `FillReversal` contain the names `@MapSubtype` and `@MapAll`. So the engine knows annotations by name, and an annotation of a third party for branches gets an error that names `@MapSubtype`, which its author did not write.

## What Changes

- A reader states the reverse of a branch and of a fill, as it does for an option: replaced, dropped, or refused with a reason.
- The two reasons for `@MapSubtype` and `@MapAll(over)` move from the engine to their readers.
- The behaviour for `@MapSubtype` and `@MapAll(over)` does not change: both still have no reverse.

Not in this change:

- A reverse for `@MapSubtype`. This would be a feature of its own.
- Other texts of the engine that propose `@Map` or a different annotation. They are correct as long as nobody replaces `@Map`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `directive-reading`: a reader states the reverse of a branch and of a fill.
- `reverse-mapping`: the reason for a declaration without a reverse comes from its reader.

## Impact

- `spi`: `DirectiveSink.branch` and `DirectiveSink.bindAll` get a statement about the reverse.
- `processor`: `ReverseDerivation` and `FillReversal`.
- `strategies-builtin`: the readers of `@MapSubtype` and `@MapAll`.
