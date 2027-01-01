# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on is commit `585bc5b8`.

The engine implements the four features, and `strategies-builtin` contains only their readers. So each new package has no strategy. Only specs of this module use the four classes, and `@AutoService` writes the service file.

This change is no shift in the architecture.

## Goals / Non-Goals

**Goals:**

- Only classes that more than one feature uses, and the reader of `@Map`, are in the root package.

**Non-Goals:**

- No change in the source of a class apart from its package and its imports.
- No change to keep the old sequence of the readers. The sequence of errors is the one effect of the move that a user can see. See Risks.

## Decisions

### D1: One package for each capability

| Package in `builtins` | Classes | Capability |
|---|---|---|
| `unmapped` | `UnmappedDirectiveReader`, `IgnoreDirectiveReader` | `unmapped-properties` |
| `equalname` | `MapAllDirectiveReader` | `equal-name-mapping` |
| `reverse` | `ReverseDirectiveReader` | `reverse-mapping` |

`@Ignore` and `@Unmapped` are one feature: `@Unmapped` sets the level for a property without a mapping, and `@Ignore` is the answer to its message.

These classes stay in the root package: `AnnotationEntries`, `Labels`, `PropertyNames`, `SwitchStyle` and `SwitchStyles` have more than one package as a user, and the requirement names `MapDirectiveReader`.

*Alternative: change the requirement, so that a reader without a strategy can stay in the root package.* No file would move. But the rule would then depend on where the feature is implemented, and a reader of the code could not predict the place of a class. Rejected.

*Alternative: one package for all four readers.* It would be a package for a kind of class and not for a feature. The requirement says that the removal of a package removes one feature. Rejected.

## Risks / Trade-offs

- [Two packages contain one class] → The package `number` has one class, too.
- [A name in a text is forgotten, such as in `MapAllDirectiveReaderSpec`, which checks the service file] → The tasks contain a search for the old names.
- [The order of the readers changes: `Extensions` orders the extensions by class name, so `MapDirectiveReader` now runs before the four moved readers] → The order has no effect on the selected plan. It changes only the sequence of the errors that `@Map`, `@MapAll`, `@Ignore` and `@Unmapped` report at the declaration of one method, because only these readers reject a declaration. Each other list of the sink has one built-in writer, or its writers kept their sequence (`MapDirectiveReader` before `MapEnumDirectiveReader`). The texts that compare two declarations of one method are sorted. No spec requires a sequence, and the full check passes. Accepted.
