# Proposal

> Planned after `compare-read-members`, which removes the copies of this rule from the engine. It has a low priority: it corrects no known error. There is no design yet.

## Why

The built-in extensions contain the rule of JavaBeans for the name of a property more than one time: `GetterPathResolver` and `Setters` have equal code for it, and `MethodPathResolver` has a pattern of its own for a getter. If one copy changes, the source and the target of a mapper can have different names for the same property.

## What Changes

- One class in `strategies-builtin` knows how the name of a method becomes the name of a property. It is used for getters, for setters, and for the methods of a builder.
- `GetterPathResolver`, `MethodPathResolver`, `Setters` and `ExtraMethods` use it, and contain no such rule.
- The behaviour does not change, and neither does the generated code.

Not in this change:

- A part of the SPI for this rule. No author of an extension has asked for it, and it can be added later without a break.
- A setting for a different rule.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

None. This is only a change of the structure, so the change has `skip_specs: true`.

## Impact

- `strategies-builtin`: the packages for accessors and for assembly, and their unit specs.
- Open for the design:
  - Whether the one class also answers which fields are data. `ExtraMethods` and `SourceData` of the engine have an equal rule for this, but they are in different modules.
  - `MethodPathResolver` leaves out each name that looks like a getter, also an `isName()` that returns a `String`. `GetterPathResolver` does not list this method either. So a path can read it, but the error for an unknown name does not propose it. A correction would change the behaviour, so it needs a decision first.
