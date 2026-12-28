# Design

## Context

See `proposal.md` - Why. Each `DirectiveReader` reads one method and calls a `DirectiveSink`. `DirectiveSinkImpl` holds the neutral facts: binds, fills, inputs, named methods, ignored paths, branches, levels and scope inputs. `DiscoverMappingsStage` makes one `MethodDirectives` for each abstract method. The abstract methods have their types with the type variables of supertypes already bound.

## Goals / Non-Goals

**Goals:** the derivation is a transformation of neutral facts. The processor learns no annotation and no key of an option. No stage after discovery knows that a method is a reverse, except for the two marks of D4.

**Non-Goals:** a comparison of plans; an error position in the first method.

## Decisions

### D1. The processor derives, not a reader

A reader declares only `DirectiveSink.reverse(Optional<String> method, Subject subject)`. The stage first reads all methods, then derives the facts of each reverse method from the sink of its first method.

Alternative: give `read` the mapper type and compare types in the reader. This needs `Types` in the SPI, the reader must resolve type variables of supertypes again, and it sees only its own annotation: declarations of other readers are not reversed. This replaces the earlier idea that a reader must see the mapper.

### D2. An option says what it becomes

`DirectiveInput` gets a statement for the reverse: replaced by an input, dropped, or not reversible with a reason. Without a statement, the derivation fails. It also gets a slot: an own input replaces a derived one with the same target, key and slot. The slot of a scalar input is empty; the slot of an enum entry is its source constant.

- `format`, `zone`: replaced by the same input.
- `defaultValue`: dropped.
- `constant`: needs no statement, because its bind has no source and gives no line.
- `@MapEnum`: replaced by the exchanged entry. The reader sees both enum types of its method, so it states "not reversible" if the target of the entry is also a source constant that goes there by its name. Two entries with one target give two inputs with one slot, which the derivation reports.

Alternative: the processor knows the keys. This breaks the rule that the core does not interpret them.

### D3. The derivation of the binds

| Fact of the first method | Derived fact |
|---|---|
| bind, source below the parameter | bind, exchanged |
| bind of the target plus bind of its argument (a default) | one exchanged bind |
| bind without source (constant) | ignored source |
| bind with a source below an ambient parameter | ignored source |
| named method | error |
| fill | exchanged fill with excluded names (D4) |
| fill with `over`, branch | error |
| ignored target | ignored source |
| ignored source, levels, scope inputs | nothing |

A derived fact is left out, and gives no error, if an own declaration covers its target (equal, prefix or inside). After that, two derived binds that cover each other are an error. Each derived fact and input gets the subject of the reverse declaration.

The argument copy of an input (the second copy for a default) is not used.

### D4. Two marks that only the derivation sets

- A derived fill has a set of names that it does not supply: each property at its level that the first method names as a target (or as a part of one) in a bind from a different name, a constant, or `@Ignore`. Without this, `@MapAll` can copy a value into the wrong property without a message.
- A derived ignored source is lenient: it never gives the error for a wrong `@Ignore`, because the author did not write it.

### D5. The selection of the first method

It uses `Types.isSameType` on the parameter and return types of the abstract methods. Nullness does not select; the usual checks report it on the derived lines. A second `reverse` declaration for one method is an error. `SharedSignatures` includes the reverse declaration in its text, so two inherited declarations must agree.

### D6. Choices made while implementing

- The SPI statement is a value `Reversal` (`replacedBy`, `dropped`, `refused(slot, reason)`) on `DirectiveInput`, set with `withReversal`; `withSlot` sets the slot. A refusal carries the slot of the reverse input, so that an own input can win over it.
- A derived fill also never gives the error "no effect". This is part of its mark of D4: an own line, or a property that the source can read and not set, can leave a derived fill with nothing to do, and the author did not write it.
- A `@MapAll` of the first method whose source is below an ambient parameter gives no derived fill. A `using` line whose source is ambient gives no line and no error, as each ambient line.
- A derived ignored source also covers each object above it that has no part with a value from the parameter, such as `dto.meta` if all of `meta` is constants. Nothing of it is lost.
- An option that only the argument of a default has counts as an option of the binding. Options without a binding are derived only for the return value.
- The enum reader refuses the reverse of an entry if it cannot see the constants of the source, such as for a type variable.
- The errors of the selection and of the derivation are transient, so a later round can resolve a generated type.
- Excluded names are compared without their case, which excludes more in case of doubt.
- The error of a refused option names the option and the first method.
- The comparison of two inherited declarations does not look at the reversal statements of the options. The enum reader states a different one for a type variable than for the bound type, so two declarations that agree would conflict, also without a reverse.
- A source that names a getter, such as `person.getLastName`, gives a target with that name, which the usual check reports. The manual says to write the property name.
- The delta of `directive-reading` did not change the requirement about one built-in reader for each annotation. It now does: the `@Reverse` reader makes eight readers.

## Risks / Trade-offs

- [An error of a later check stands at `@Reverse` and does not name the line of the first method] → The errors of the derivation itself name it. Improve later if users need it.
- [One error of the derivation can cause a second error about an unset property] → Accept, unless the usual suppression for a method with errors covers it.
- [A new method breaks a `@Reverse` without a name] → Intended. The error names the candidates.
- [Lenient marks and excluded names add state that only this feature uses] → Both stay in the processor, not in the SPI.

## Migration Plan

This is part of a release with breaking changes. A third-party reader compiles without a change if it only calls the sink. A third-party implementation of `DirectiveSink` needs the new method.
