# Design

## Context

See `proposal.md` for the reason and `specs/` for the behaviour. These facts of the present code shape the design:

- `MapAllDirectiveReader` gives each `@MapAll` to `DirectiveSink.bindAll`, which records a `Fill` with a target path, a source path and the place.
- `EqualNames.supply` replaces the fills of one target by one `Binding` for each supplied property. After this step, nothing in the search knows that a `@MapAll` exists. A property with more than one source is a duplicate.
- `TargetCheck` calls `EqualNames` only for the open properties. A `@Map`, an `@Ignore` or a more exact `@MapAll` thus already wins.
- `SourceCheck` runs after the names are resolved. It collects the source paths of the tree and compares them with the data of each checked object. It returns at once if the level is `IGNORE` and the method has no `@Ignore` for a source.
- `SourcePathCheck.hiddenReason` says why a class has a member that the generated class cannot use.
- An error of a name is transient: the mapper waits for the next round, because a different processor can add members.
- `DirectiveSink.bindAll` was added after 1.3.2, so no release contains it.

This was checked with compiled mappers of the present build:

| Case | Result |
|---|---|
| two `@MapAll` with overlapping names | refused as a duplicate |
| Lombok after percolate, one `@MapAll` | the accessor is missing in the first round, percolate reports the error, waits, and then maps the property |
| Lombok after percolate, two `@MapAll`, and only the first source gets its accessor from Lombok | **no error, and the value comes from the wrong source** |

Certainty: high for D1, D2 and D4, because the present behaviour was run and the code was read. Medium-high for D3 and D5. Nothing was prototyped.

## Goals / Non-Goals

**Goals:**
- The search, the strategies and the generated code do not change.
- One rule decides which object supplies a property, and it is in one place.
- No value of the patch disappears without a message.

**Non-Goals:**
- A decision at runtime. No generated code compares the two objects.
- More than two layers in one declaration.
- A new annotation for patches.

## Architecture

**There is no shift in the architecture.** The change is a part of the resolution of names, before the search. The result of this step has the same form as today: one binding with one source path for each property.

```mermaid
flowchart LR
  A["@MapAll(source, over)"] --> R["reader"]
  R -->|"bindAll with two paths"| F["Fill"]
  F --> E["EqualNames:<br/>which object supplies the name?"]
  E --> B["tree of bindings,<br/>one source path for each property"]
  B --> S["check of the source"]
  F --> S
  B --> G["search and generation<br/>(no change)"]
```

How `EqualNames` selects the object for one open property and one mapping:

```mermaid
flowchart TD
  A{"can the generated class read<br/>the name at source?"} -->|yes| P["source supplies it"]
  A -->|no| O{"can it read<br/>the name at over?"}
  O -->|no| N["this mapping supplies nothing"]
  O -->|yes| H{"does the class at source have<br/>a member that cannot be used?"}
  H -->|yes| X["error: names the path and the reason"]
  H -->|no| C["over supplies it"]
  P --> D{"does a second mapping<br/>supply it too?"}
  C --> D
  D -->|yes| U["error: a duplicate"]
  D -->|no| B["one binding"]
```

## Decisions

### D1. A member of `@MapAll`, and one entry of the sink

`@MapAll` gets `String over() default ""`. `DirectiveSink.bindAll` gets a parameter for the path of the second object, between the source path and the place. An empty path means none, as for the source path of `bind`. `Fill` gets the same path.

An `over` that the author writes as `""` is refused by the reader, because it names no object. For `target` and `source`, `""` stays equal to a member that is not written.

`SharedSignatures.fillText` must contain the new path, so that two inherited declarations with a different `over` are an error.

Alternative: a second method beside `bindAll`. Rejected: no release contains `bindAll`, and two methods for one fact are not a clean model.

Alternative: a mark at the second `@MapAll`, such as `rest = true`. Rejected: the reader of the code must then combine two lines, and the check of the patch does not know which object the patch is.

Alternative: the later `@MapAll` wins. Rejected: the author of this project decided that the order never decides.

### D2. A mapping supplies a property from one of its objects

A resolved mapping in `EqualNames` has its source and optionally the object at `over`, each with its path and its types. For each open property, a mapping gives at most one supply: from its source, else from `over`. The path of the supply goes into the binding and into the text of an error.

A duplicate is a property with a supply from more than one mapping, as today. Two mappings with the same `over` thus are a duplicate for each property that only `over` has. The error then names one path two times, so equal paths are named one time.

The path at `over` is resolved with the steps for the source path: `SourcePathCheck.text` for a wrong name, and the refusal of a sequence. The errors stand at the annotation.

If none of the mappings has an `over`, the text for a duplicate also says: `or declare with 'over' which object wins`. Percolate does not propose which one, because it does not know it.

### D3. A member that cannot be read stops the fallback to the second object

Without this rule, `over` would hide a mistake. If `lastName` of the patch has no accessor, the names say that only the current object has it. The mapper would then compile, and the update would be lost.

`EqualNames` already has the text for such a member in `cannotRead`. It is now an error if `over` could supply the property. The property counts as settled, so there is no second error for a missing supply.

This also solves most of the problem with the order of Lombok. The field of the patch exists in the first round, but without an accessor. The error is transient, so percolate waits for the next round, and there it finds the accessor. The experiment above shows that percolate already does this for one `@MapAll`.

Alternative: only the advice in the manual to put Lombok first. Rejected: the wrong result has no message.

### D4. The check of the source knows the two roles

A checked object gets two more facts: if it is laid over a second one, and which of its properties are replaced.

- **The object at `source` of a mapping with an `over`** is checked as with the level `ERROR`. The early return of the check must not apply to a method with such a mapping.
- **The object at `over`** is a checked object as each source of a `@MapAll`, with the level of the method. A property of it is replaced if the resolved binding of the target of the mapping has a member with this name, and no path reads the property. An ignored target is no member, so its current value is reported. This is intended: `@Ignore(target = "version")` does not keep the current version, and an author can expect that it does.

If more than one mapping or a parameter gives the same path, the facts are put together: the object is laid over a second one if one of them says so, and the replaced properties are the ones of all of them. The place of the message is the mapping with the `over`. Without one, the present order stays.

A name in `@Ignore(source = …)` that is replaced is refused with a new reason, because the check does not ask for it.

Alternative: the level of the source decides for the patch too. Rejected: the default is `IGNORE`, so the most probable mistake, a different name, would have no message.

Alternative: the default for the patch is `ERROR`, and an explicit level wins. Rejected: a level at the mapper type or in the options is written for other methods, and would switch off the check here without intent. `@Ignore` names the property and is sufficient.

### D5. A second object without an effect

`EqualNames` reports a mapping without an effect as an idle mapping. `SupplyCheck` reports it, or makes it a part of the error for a missing supply, or leaves it out after a wrong declaration. The error for an `over` without an effect uses the same way, so it follows the same rules. If the source of the mapping has no effect, only this is said.

The text gives one of two reasons:

- the object at `over` has no property with the name of an open property;
- the object at `source` or a different declaration supplies all of them.

### D6. The page of the manual

The new page `merging-changes.adoc` is in `strategies-builtin/src/docs`, next to the page for `@MapAll`, and has the title "Merging a change into an object". The navigation has it after "Unmapped properties". It has this structure:

1. The rule: `patch` is laid over `current`, the names decide, and a `null` is a value.
2. A table: the shape of the patch, and the declaration for it.
3. One section for each case, with a compiled mapper, its classes and its generated code.
4. A table for a new property in the patch, in the current object or in both.
5. The limits: collections, delta updates with the method for one property, and the order of Lombok.

The mappers are in the test package `docs/merging`. The example with a method for one property reads the current object through an `@Ambient` parameter.

| Case | Classes |
|---|---|
| equal names | `Customer`, `CustomerPatch` |
| a different name | `Customer`, `RenamePatch` with `surname` |
| a complete nested object | `Contact` with an `Address`, `AddressPatch` |
| a nested object with more properties | `Branch` with an `Office` that has a `country`, `OfficePatch` |
| a property that belongs in a nested object | `Contact`, `CityPatch` |
| a version that stays | `Document` with a `version`, `DocumentPatch` |
| a delta for one property | `Profile`, `ProfileDelta` |

The names are proposals. The implementation can use fewer classes if the page stays easy to read.

## Risks / Trade-offs

- [The patch gets a property that the target already has] → The value then comes from the patch without a new declaration. This is what `over` states. The table of the manual says it.
- [The patch contains an `id` or a `version`, and they replace the current ones] → The page has a section for this case.
- [Lombok runs after percolate, and a property with a different name gets its accessor from Lombok] → Percolate cannot read the property, so it does not ask for it, and the value is lost. D3 does not find this, because the target has no property with this name. The page says to put Lombok first.
- [A part of the patch, such as `patch.address`, is `null`] → Each value from it is then `null`, as for each `@MapAll`. If the target accepts this, the current address is replaced by an address with `null` values. The manual says that the patch must be complete for its part.
- [A calculated value in the patch, such as `getStatus()`, has the name of a property of the target] → It supplies the property, as for each `@MapAll`. An explicit `@Map` wins.
- [`EqualNames` and `SourceCheck` are near the limits of PMD] → The selection of the object for one property goes into a class of its own if a limit is reached. No suppression.

## Migration Plan

A mapper needs no change, because the new member is optional. The migration page already lists `bindAll` as a new method of `DirectiveSink`, so it needs no new entry. A reader that was written against a snapshot of 2.0.0 passes an empty list as the new argument.

## Corrections during the implementation

Structure:

* `EqualNames` is split. `MappingSources` resolves the paths of a mapping, `ObjectSelection` selects the object for one
  property (D2, D3), and `IdleMappings` reports a mapping without an effect.
* `CheckedObjects` collects the objects that the source check looks at (D4). Each has a standing: patch, below (only at
  an `over`) or plain.
* D4 needs the mappings and the members that they supply. `CheckedObjects` takes the mappings from the directives of the
  method, and the members from the tree that `TargetCheck` returns. `TargetCheck` and `Binding` do not change.

Small decisions:

* A rejected declaration suppresses the error of D3. A mapping with that error is not also reported as idle.
* An `over` without an effect has a third reason, "it cannot read ...", as a `source` without an effect has.
* The hint about `over` in the text for a duplicate appears only if no supplying mapping has an `over`.
* A rejected empty `over` adds no mappings.

Known limits:

* An object that is a patch of one mapping and the `over` of another one does not report a replaced property.
* If the same `source` has two `@MapAll` with a different `over`, only the first one is used for the other checks.
* For a property that is only at `over`, the messages of the source check say "a source of `@MapAll`".
* The risk about Lombok is smaller than described above. A property with a different name is lost only if nothing makes
  percolate wait for a later round. If Lombok creates all accessors of the patch, and one name is equal, percolate
  waits, sees the other property, and reports it. `SameModuleLombokSpec` shows both cases, and the manual says it.
