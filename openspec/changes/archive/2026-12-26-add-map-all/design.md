# Design

## Context

See `proposal.md` for the reason and `specs/equal-name-mapping` for the behaviour. These facts of the present code shape the design:

- The names of a mapper are resolved before the search for conversions (`ResolveNamesStage`). `BindingTree` makes a raw tree from the declarations. `TargetCheck` walks it with the properties of each target, and its result is the tree that the search uses.
- `TargetCheck.properties` already knows all properties, the declared ones and the unset ones. It reports the rest as missing.
- `SourceReads.reads(type, name)` answers if a source has a property. The walk of a `@Map` source uses the same question.
- A `Binding` in the resolved tree is a part of the key of a goal. Two equal trees thus give the same plan and the same code.
- A builder and setters are called in the order of the members of the `Binding`.
- A path of a source can have more than one type, because a segment can have more than one accessor (`SourcePathCheck.types`).

This design is not prototyped. Certainty: high for D1 to D4, medium-high for D5 and D6.

## Goals / Non-Goals

**Goals:**
- After the resolution of names, nothing in the processor knows that a `@MapAll` existed, apart from the positions of errors.
- One place decides which properties are open.

**Non-Goals:**
- A new kind of goal, rule or cost.
- An option that makes the check for completeness weaker.
- A check for properties of the source that nothing reads. D3 keeps the list of the reads in one place, so a later change can use it.

## Architecture

**There is no shift in the architecture.** The declaration ends in the layer that resolves names. The engine stays driven by the target: the open properties of the target ask the sources, and no source pushes its properties into the target.

```mermaid
flowchart LR
  A["@Map, @Unset, @MapAll"] -->|readers| D["MethodDirectives"]
  D --> B["BindingTree<br/>raw tree with fills"]
  B --> T["TargetCheck"]
  T -->|"open properties"| E["EqualNames"]
  E -->|"one binding for each name"| T
  T --> R["resolved tree<br/>only bindings"]
  R --> S["search, plan, code<br/>no change"]
```

How one open property gets its supply:

```mermaid
flowchart TD
  P["property of the target"] --> Q{"declared or unset,<br/>also a part of it?"}
  Q -->|yes| U["use the declaration"]
  Q -->|no| X{"demanded?"}
  X -->|"no, an extra"| N["ignore it"]
  X -->|yes| F{"how many @MapAll of this target<br/>can read the name?"}
  F -->|one| O["binding from that source"]
  F -->|none| M["error: nothing sets it"]
  F -->|more| E["error: duplicate"]
```

## Decisions

### D1. A fill is an entry of its own in the sink

`DirectiveSink.bindAll(List<String> targetPath, List<String> sourcePath, Subject subject)`. An empty source path means the implicit source of the method. `DirectiveSinkImpl` and `MethodDirectives` keep the fills apart from the binds.

Alternative: the reader makes the `bind` calls itself. Rejected: a reader sees only the method and its annotations. It would need the forms of construction and the accessors, which only the strategies know, and it cannot see the declarations of other readers.

Alternative: a `bind` with a special path such as `*`. Rejected: each user of a `Bind` would need a check for it.

These places must include the fills, else a `@MapAll` is ignored without an error: `DirectiveSinkImpl.declaresMapping` (a method with a body) and `SharedSignatures.directives` (two inherited declarations).

### D2. The raw tree has the fills, the resolved tree does not

`BindingTree` puts a fill at the node of its target path and creates the nodes above it. A fill for `address` thus makes `address` a declared member of its parent, and "a more exact declaration wins" needs no code of its own.

`Binding.isBuilt()` is true for a node with fills, so `TargetCheck` checks a target that has only a `@MapAll`. `TargetCheck` returns a `Binding` without fills. A `Binding` with fills never becomes a part of the key of a goal.

Alternative: a second type for the raw tree. It is cleaner, because a fill cannot reach the search by accident, but it doubles a class with nine fields. Rejected for this change; a unit spec checks that the result has no fills.

### D3. `EqualNames` supplies the open properties

A new class in the package `resolve` gets the open properties, the fills of the node with their types, and the inputs. It gives the new bindings, the duplicates, and the fills without an effect. `TargetCheck` calls it after the declared members and the unset names, and before `missing`.

- A property is open if it is demanded, and neither the members nor the unset names have it.
- A source supplies a property if `SourceReads.reads` finds the name for one of the types of the path. This is the question of a `@Map` with the same path, so both accept the same names.
- Each new binding goes through `TargetCheck.supply`, as a declared one. The selection between overloaded setters then works without new code.
- A duplicate is removed from the missing properties, so it is reported one time.
- If a declaration of the method was rejected, or if a name of this target is wrong, only this error is reported. A fill without an effect is then not reported, because the wrong name can be the reason.

The new members follow the declared ones, in the order of the properties of the shape. The generated code is thus stable.

### D4. An error decides about duplicates, and nothing else

Rejected alternatives:

| Rule | Why not |
|---|---|
| The first `@MapAll` wins | a new property of the first source silently changes the source of a target |
| The type or a possible conversion decides | a new conversion method silently changes the source; it breaks "names associate, types convert" |
| The shorter path wins | the same problem as the first rule |
| A list of exclusions in `@MapAll` | possible later without a break; a `@Map` or an `@Unset` is sufficient now |

The cost: entities often share `id`, `version` and times of changes, so two entities can need some more `@Map` lines.

### D5. A `@MapAll` opens only the object that it names

A parameter is never a source by its own name. For `map(Person person, String nickname)`, the target `nickname` needs a `@Map`. Else the name `address` could mean the parameter `address` or the property `person.address`, and a new parameter would add candidates. The error for the missing property proposes the `@Map` line.

If `source` is left out, `MethodInputs.implicit()` gives the source. This is the rule for a return value without a `@Map`. The resolution replaces the empty path by the name of the parameter before it compares two fills, so that `@MapAll` and `@MapAll(source = "person")` are the same declaration.

### D6. The errors

All errors use the words of the author and stand at the `@MapAll`, or at the method if the compiler has no position:

| Case | Text |
|---|---|
| duplicate | `more than one @MapAll supplies 'id' (customer.id, address.id). Add a @Map for each, such as @Map(target = "id", source = "customer.id")` |
| missing, similar name | the present text of a missing property, and `Did you mean 'person.userName'?` |
| missing, equal parameter | the present text, and `@Map(target = "nickname", source = "nickname")` |
| no effect | `@MapAll from 'person' has no effect: ...` with the reason: no equal name, or no open property |
| no source | `@MapAll needs a source, because the method has more than one parameter: customer, address` |

`SourcePathCheck.check` takes a `Bind`. It must also accept the path of a fill. The texts for a sequence and for a target without a form name the first declared part of the target. A target with only a `@MapAll` has no such part, so both need a variant.

A conversion can fail for a property that a `@MapAll` supplies. `RealisationDiagnosticsStage.placeOf` finds no `Bind` for it. It then takes the position of the `@MapAll` for the parent of the target if there is exactly one, else the method. The text names the source and the target already.

## Risks / Trade-offs

- [A method without parameters that is no accessor, such as `next()`, supplies a property with the same name] → This is the rule of a `@Map` for the same path. The author can write a `@Map` or an `@Unset`.
- [A property with an equal name and a different meaning is mapped without a question, also if it is added later] → This is what the author asks for with `@MapAll`. The manual says it. An author who does not want this uses `@Map` lines.
- [A property of the source that nothing reads is not reported] → The manual says it. A later change can add the check.
- [A class that a different annotation processor generates is not complete] → The errors of this stage are transient, and a later round tries again. A mapper is not generated from an incomplete type.
- [`TargetCheck` is large, and PMD limits the number of parameters and the complexity] → `EqualNames` is a class of its own, and gets one value object.
- [The new abstract method breaks an implementor of `DirectiveSink`] → 2.0.0 is a breaking release. Readers call the sink and do not implement it.

## Migration Plan

No mapper must change. An implementor of `DirectiveSink` adds `bindAll`. To go back, replace a `@MapAll` with the `@Map` lines that it stands for.

## Corrections during the implementation

- D1: a fill is a class of its own, `Fill`, and no `Bind`.
- D3: `EqualNames` also resolves the source of each fill. It adds the `@MapAll` to the positions of the scope for each property that it supplies, so that a later error stands there.
- D3: a new class, `SupplyCheck`, says which properties are open and reports the missing ones. `TargetCheck` was too large for PMD with this work.
- D3: a `@MapAll` without an effect, while properties of the same target are missing, is a part of the one error for the missing properties. It is not a second error.
- D3: a `@MapAll` with a wrong source stops the errors for missing properties and for no effect of its target. A rejected declaration stops these and the duplicates. A wrong name of a target stops only the error for no effect.
- D6: javac gives no position for a repeated annotation. An error of a method with two or more `@MapAll` thus stands at the method.
- D6: `SourcePathCheck.check` did not change. `EqualNames` uses `SourcePathCheck.text` for the path of a fill.
- D6: the text for an `@Unset` of a property that has a supply now says "has a @Map or a @MapAll too", because a nested `@MapAll` can be this supply.
- D6: an error for a missing property proposes a name only if the target has a `@MapAll`. It does not propose a name that a property of the target has.
- D6: if a `@MapAll` has no effect and the target has no open property, the text says "has no property without a declaration".

## Corrections after the verification

- D3: an error for a wrong declaration of a part, at any depth, also stops the error for a `@MapAll` without an effect. A typo in a nested target or an `@Unset` of a property that cannot be left out gave two errors before.
- D3: the fills are grouped by the path that they read. A declaration that is written two times gives each error of its source one time. A repeated `@MapAll` is not also reported as one without an effect.
- D3: `EqualNames.distinct` and `keep` do not exist any more.
- D6: if a source has the name, but the generated class cannot use the member, the error says `cannot read 'person.name'` with the reason, as the error of a `@Map` does. The source still does not supply the property.
- D6: each proposal is a sentence of its own, and the same sentence stands one time.
- D2: a `@MapAll` whose target path has the internal name of the argument of a default is refused. It was ignored without an error.
- D1: `MapDirectiveReader` and `MapAllDirectiveReader` share `AnnotationEntries.pathOf`.
- Risks: the statement "A mapper is not generated from an incomplete type" is not true in all cases. Percolate waits for a later round only after an error. If a processor such as Lombok runs after percolate, and only one of two sources looks complete, the mapper is generated with that source. The manual says to put such a processor before percolate. The same limit exists without `@MapAll`: a setter that Lombok adds later is not asked for.
