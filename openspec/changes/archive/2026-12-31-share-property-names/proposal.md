# Proposal

> Planned after `compare-read-members`, which removes the copies of this rule from the engine. It also makes one rule of the getters the same everywhere.

## Why

The built-in extensions contain the rule of JavaBeans for the name of a property more than one time: `GetterPathResolver` and `Setters` have equal code for it, and `MethodPathResolver` has a pattern of its own for a getter. If one copy changes, the source and the target of a mapper can have different names for the same property.

The copies already differ. A method such as `String isOpen()` is no getter, because its result is no `boolean`. `GetterPathResolver` knows this. `MethodPathResolver` and `ExtraMethods` do not. So a path can read `person.isOpen`, but no accessor lists this name: the error for an unknown name does not propose it, and the check for unread source properties never asks for it.

## What Changes

- One class in `strategies-builtin` knows how the name of a method becomes the name of a property. It is used for getters, for setters, and for the methods of a builder.
- `GetterPathResolver`, `MethodPathResolver`, `Setters` and `ExtraMethods` use it, and contain no such rule.
- A method `isX()` is a getter only if its result is a `boolean` or a `Boolean`. Each built-in extension uses this one rule.
- `MethodPathResolver` lists a method such as `String isOpen()` under its own name. The error for an unknown name proposes it.
- **BREAKING** The check for unread source properties asks for such a method if it is data. A mapper with the level `ERROR` can get a new error.
- A builder of a class with `String isOpen()` no longer counts a method `open` as a property because of this method.
- `GetterPathResolver` no longer lists a static method such as `static String getDefault()`, because no path can read it. So the error for an unknown name does not propose it, and the check for unread source properties does not ask for a field because of it.
- No path changes what it reads. The generated code changes only for a builder of such a class with a method `open` and a `@MapAll`: `open` is no property then, so `@MapAll` does not set it (design D3).

Not in this change:

- A part of the SPI for this rule. No author of an extension has asked for it, and it can be added later without a break.
- A setting for a different rule.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `source-path-resolution`: when a method is a getter, and under which name an accessor lists it.
- `user-manual`: the migration page names the new message.

## Impact

- `strategies-builtin`: the packages for accessors and for assembly, and their unit specs.
- The migration page.
