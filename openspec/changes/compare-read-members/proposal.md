# Proposal

> Planned after `narrow-type-seam` and before `organize-spi-packages`, because it changes a type of the SPI.

## Why

Each read of a source path goes through `Accessor`. But the check for source properties that nothing reads compares names, and the engine contains the rule for `get` and `is` two times for it. So the check does not understand an accessor of a third party with a different rule.

A test on 2026-12-30 with the `FetchAccessor` of the manual, which reads `name` with `fetchName()`, and with the level `ERROR` for the source:

| Method of the source interface | Path | Result |
|---|---|---|
| `getName()` | `person.name`, `person.getName` | compiles |
| `fetchName()` | `person.fetchName` | compiles |
| `fetchName()` | `person.name` | error: nothing reads `person.fetchName` |

The last error is wrong, because the path calls `fetchName()`.

## What Changes

- **BREAKING** A `Read` states the member that it reads. Today it has only a position for the text of an error. A read without a member, such as `node.get("x")`, stays possible.
- Two segments of a source path are the same property if they read the same member, or if their names are equal apart from the case of the letters. This applies to `@Map`, `@MapAll` and `@Ignore`.
- A segment is data if an instance field that is not `transient` has its name, or if it reads an abstract method whose result is not the type itself. The name of the method has no effect.
- The engine contains no rule for `get` and `is`. Only an accessor knows how a name becomes a member.
- The names of a target follow one rule: equal, or different only in the case of the first letter. No accessor reads a target, so no accessor has a part in it.
- For the built-in accessors, one rare case changes. A method such as `String isOpen()` is no getter, because its result is no `boolean`. Today a path to `isOpen` also counts as a read of a property `open`, although the generated code never reads `open`. Then `open` is reported.

Not in this change:

- One way to find the fields of a class for all stages. The check also needs private fields, which no accessor can read.
- One lookup for all stages. The names are checked before the search, and the search builds the code. Both ask the same accessors.
- The rule for `get` and `is` in the built-in extensions. See `share-property-names`.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `unmapped-properties`: when a path reads a property, and which names are data. Both requirements name a getter or an accessor today.
- `source-path-resolution`: what the built-in accessors state about the member that they read.
- `expansion-strategy-spi`: a `Read` states its member.
- `user-manual`: the part about an accessor on the page for authors.

## Impact

- `spi`: `Read`. An accessor of a third party must say which member it reads, or that it reads none. It does not compile before that.
- `processor`: `SourceReads`, `SourceData`, `PathMatch`, `SourceCheck`, `CheckedObjects` and `TargetCheck`, and the callers of `SourcePathCheck.types`.
- `strategies-builtin`: the three accessors, `FetchAccessor` of the manual and the accessor in the test sources.
- The page for authors, the page about unmapped properties, and the migration page.
- No generated code changes.
