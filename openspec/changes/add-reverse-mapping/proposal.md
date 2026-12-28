# Proposal

## Why

Many mappers have two directions: an entity to a DTO, and the DTO back to the entity. The author writes each rename, path and enum entry two times, and a typing error can exchange two properties of the same type. Percolate can derive the second direction from the first one.

## What Changes

- A new annotation `@Reverse` on an abstract method says: derive the declarations of this method from a different method of the mapper.
- The name of that method is optional: `@Reverse` or `@Reverse("toDto")`.
- A candidate is an abstract method of the mapper, declared or inherited, that agrees with all these conditions:
  - Its source type is the return type of the reverse method, and its return type is the source type of the reverse method.
  - It has exactly one parameter that is not `@Ambient`. The reverse method also has exactly one.
  - It has no `@Reverse`.
- A method of a type in `uses` is not a candidate.
- Without a name, exactly one candidate must exist. No candidate is an error. More than one candidate is an error that lists them and asks for a name.
- With a name, the name selects the candidate. The error says why, if the named method is not a candidate, or if two overloads are candidates.
- An own `@Map` or `@Ignore(target = ...)` at the reverse method replaces the derived line for that target.
- The derived lines go through the usual checks. A property that nothing sets is reported as today.
- An error of a derived line stands at `@Reverse`.
- A derived `@MapAll` does not copy a property that the first method did not fill from a property with the same name.
- A property that the first method sets with `constant` is not reported as unread.

The derived lines:

| Declaration of the first method | Declaration of the reverse method |
|---|---|
| A rename or a nested path | Source and target are exchanged |
| `@MapAll` | `@MapAll` in the other direction |
| `@MapEnum` | Source and target are exchanged. Two entries that become one are an error |
| `format`, `zone` | Copied |
| `defaultValue` | Source and target are exchanged, the default is removed |
| `constant` | No line |
| `@Ignore(target = ...)` | `@Ignore(source = ...)` |
| `using` | Error, unless the reverse method has an own line for the property |
| One source that feeds two targets | Error, unless the reverse method has an own line for the property |

Not in this change:

- A check that two methods, which the author writes in full, agree.
- A proof that a round trip keeps each value. These losses stay without a message: a `List` that goes into a `Set`, a date `format` without a time, a `defaultValue` that replaces `null`, and a loss inside a method of the author.
- The reverse of `@MapSubtype` and of a patch (`@MapAll` with `over`). Each is an error.

## Capabilities

### New Capabilities

- `reverse-mapping`: the `@Reverse` declaration, the selection of the first method, the derived lines and their errors.

### Modified Capabilities

- `directive-reading`: a reader can declare a reverse method, and can say what an option becomes in the reverse direction.
- `user-manual`: the description of `@Reverse` and its limits.

## Impact

- `annotations`: the new annotation `Reverse`.
- `spi`: a new entry of `DirectiveSink`, and new information in `DirectiveInput`. A reader does not see the other methods of the mapper.
- `strategies-builtin`: a reader for `@Reverse`. The readers of `@Map` and `@MapEnum` say what their options become.
- `processor`: it selects the first method and derives the declarations from the neutral facts of the readers. It does not compare plans. The declarations of a third-party reader are reversed too.
- A mapper with `@Reverse` without a name stops to compile if a second candidate is added. The name corrects this.
