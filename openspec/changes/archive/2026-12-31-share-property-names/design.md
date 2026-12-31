# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on is commit `dd1c15a9`, and `compare-read-members` on top of it. That change removes the copies in the engine and changes how the accessors make a `Read`. It does not change the rule for names in `strategies-builtin`.

These classes of `strategies-builtin` contain the rule today:

| Class | What it contains |
|---|---|
| `GetterPathResolver` | From a method name to a property, from a property to a method name, and the decapitalization |
| `Setters` | From a method name to a property for one prefix, with code equal to that of `GetterPathResolver` |
| `MethodPathResolver` | A pattern for "this name looks like a getter" |
| `ExtraMethods` | The prefixes `get` and `is`, through `Setters` |

Only `GetterPathResolver` asks for a `boolean` result with the prefix `is`.

The builders use `Setters` through `BuilderAssembly.prefixed`.

This change is no shift in the architecture. It adds no type to the SPI and no dependency between modules.

## Goals / Non-Goals

**Goals:**

- Only one class decides how a method name and a property name belong to each other.
- Each built-in extension has the same answer to "is this method a getter".
- Each path reads what it reads today, and each target stays as it is, except for the builder of D3.

**Non-Goals:**

- No property `open` for a `String isOpen()`. It is a method with the name `isOpen`.
- No shared answer to "which fields are data". Only `ExtraMethods` has this rule in this module. The engine has its own, and a shared one needs a part in the SPI.

## Decisions

### D1: A utility class in the package of the built-ins

`PropertyNames` is a `@UtilityClass` in `io.github.joke.percolate.spi.builtins`, because `accessor` and `assembly` both use it.

| Function | Result | Users |
|---|---|---|
| `property(name, prefix)` | The property of the method name, or empty. An empty prefix gives the name itself. | `Setters`, `BuilderAssembly` |
| `getterProperty(method, ctx)` | The property for the prefix `get`, else for `is` if the result is a `boolean`, or empty | `GetterPathResolver`, `MethodPathResolver`, `ExtraMethods` |
| `isBoolean(method, ctx)` | Whether the result is a `boolean` or a `Boolean` | `GetterPathResolver`, for the read of a segment |
| `method(prefix, property)` | `prefix` and the property with a capital first letter | `GetterPathResolver` |

```mermaid
flowchart LR
    G[GetterPathResolver] --> P[PropertyNames]
    M[MethodPathResolver] --> P
    S[Setters] --> P
    E[ExtraMethods] --> P
    B["BuilderAssembly<br/>and the builders"] --> P
```

A setter and a builder still select their prefix, such as `set` or `with`. Only the getter is a convention that three classes share, so the class knows it.

*Alternative: an object that each extension gets.* `ServiceLoader` creates the extensions without arguments, and the functions have no state. The module uses utility classes for this already. Rejected.

*Alternative: `Setters` keeps the rule, and the accessors use it.* The accessors would depend on the assembly of objects. Rejected.

### D2: The two directions stay different

`method(prefix, property)` is not the reverse of `property(method, prefix)`:

| Segment | Getter that it reads | Name that the accessor lists for this getter |
|---|---|---|
| `name`, `Name` | `getName()` | `name` |
| `XCoordinate`, `xCoordinate` | `getXCoordinate()` | `XCoordinate` |

So `GetterPathResolver.accessors` continues to build the method name from the segment. It does not compare the segment with the listed names.

*Alternative: compare the segment with `property(method, "get")`.* One direction would be sufficient, but the paths `person.Name` and `person.xCoordinate` would not compile. Rejected.

### D3: One rule says what a getter is

`getterProperty` replaces the pattern of `MethodPathResolver`, the two prefixes of `ExtraMethods` and the check in `GetterPathResolver`. The two accessors are then complements for the instance methods without parameters that give a value: each one, except those of `Object`, is listed by exactly one of them.

| Method | Listed as, today | Listed as, after |
|---|---|---|
| `String getName()`, `boolean isActive()` | `name`, `active` | the same |
| `String isOpen()` | nothing | `isOpen`, by `MethodPathResolver` |

The new name in the list has these effects:

- The error for an unknown name shows and proposes `isOpen`.
- The check for unread properties asks for `isOpen` if it is data, for example an abstract method of an interface.
- `@MapAll` does not change. It reads each property of the target by its name, and does not use the list.

In `ExtraMethods`, an abstract `String isOpen()` is data with the name `isOpen`, not `open`. A builder method `open` is then no property because of this method. The requirement "A method of a builder can be no property" says "no accessor of its name", so this follows it better.

Such a builder behaves differently in two cases:

- With the builder methods `isOpen` and `open`, `open` is now an extra. As for each extra, completeness does not demand it, and `@MapAll` does not supply it. So a mapper with a `@MapAll` no longer sets `open`, although its source has this name. A `@Map` sets it.
- With a method `open` and no method `isOpen`, the methods do not cover the data of the class. So each method of the builder is a property, also one that was an extra before, such as `tag`.

Both are accepted. They follow from the rule, and extras and `@MapAll` are new in 2.0.0.

*Alternative: `isX()` with each result is a getter.* This is one rule, too. But JavaBeans does not say so, and `person.open` would then call `isOpen()` for a `String`. Rejected.

The pattern also differs from `Character.isUpperCase(char)` for an uppercase letter outside of the Basic Multilingual Plane. `MethodPathResolver` then lists such a method, and no method is lost. This is accepted.

### D4: An accessor lists no static method

`GetterPathResolver.accessors` does not read a static method, but `GetterPathResolver.segments` lists it. `MethodPathResolver` leaves it out in both. `GetterPathResolver.segments` now leaves it out, too.

The list has these users, so the effects are:

- The error for an unknown name no longer shows or proposes the name of a static getter.
- The check for unread properties no longer asks for a field only because a static getter has its name. No path can read such a property.

The test is in `segment`, not in `PropertyNames`: it is about the method, not about its name.

### Choices made during the implementation

- `GetterPathResolver.getterSegment` is removed. It only called `getterProperty`, so `segment` calls it. The rows of its spec are now rows of `segment`.
- `ExtraMethods.propertyOf(Member)` stays, because it still has content: a method that is no getter keeps its name. It now gets the `ResolveCtx`.
- The helpers of `PropertyNames` are `isPrefixed` (before: `hasPrefix` and `isAccessorName`) and `decapitalize`, both package-private.
- The compile tests are in `matrix/GetterNameSpec`.
- "Which names are properties" in `unmapped-properties.adoc` needs no change: it already says that a name must be readable by a path.

## Risks / Trade-offs

- [A public class in the built-ins looks like a part of the SPI] → It is in `strategies-builtin`, not in `spi`. `organize-spi-packages` moves the package of the built-ins out of `spi`.
- [A small change of behaviour stays unseen, for example for `person.Name`] → The rows of D2 are specs before the code changes, and they pass before and after.
- [A mapper with the level `ERROR` gets a new error] → The migration page names the case with its two solutions, a `@Map` or an `@Ignore`. 2.0.0 is not released.
