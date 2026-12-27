# Proposal

Status: an idea to remember, recorded on 2026-12-27. The open questions need an answer before the design starts.

## Why

A target property often needs more than one source value, for example a full name from a first name and a last name. A method that `using` names can have only one parameter without `@Ambient`. So the author must give it the complete source object. The method then depends on the class of the source, and percolate cannot see which properties it reads. A check for source properties that nothing reads is not exact for such a method.

This is what works today, checked with compiled mappers:

| Declaration | Result |
|---|---|
| `source = "person", using = "fullName"` with `fullName(Person)` | works, but the read properties are hidden |
| `source = "person.first", using = "join"` with `join(String, @Ambient String separator)` | works, if the mapper method has an `@Ambient` parameter with the name `separator` |
| the same, but the parameter of the mapper method has no `@Ambient` | an error |
| `using = "join"` with `join(String, String)` | an error: exactly one mapped parameter is permitted |
| `using` without a `source` | an error |

## What Changes

- A binding with `using` can name more than one source, for example:

  `@Map(target = "fullName", source = {"person.first", "person.last"}, using = "join")`

- Percolate gives each source to one parameter of the method, and converts each of them if necessary, as it does for one source.
- `@Ambient` parameters of the method are supplied as before.
- More than one source without `using` is an error, because nothing says how to combine the values.

Not in this change:

- An expression language in the annotation.
- The parameters of the mapper method as arguments without a declaration. `@Ambient` is never implicit, and this stays so.

## Open questions

- Are the sources assigned by position or by the name of the parameter? The position is simple, but two parameters of the same type can be exchanged without an error. The names of parameters are not always available for a compiled class.
- Is `source` a list, or does the binding get a new member? A list keeps `source = "a"` valid, but a third-party reader of the annotation sees a different type.
- What happens if one of the sources is `null` and its parameter does not accept `null`? For one source, the method is not called and the target is absent.
- To which source do `defaultValue`, `format` and `zone` apply? An error for more than one source is the simplest rule.
- How are overloads with a different number of parameters selected?

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `explicit-conversion-method`: the number of sources and of parameters, their assignment, and the errors.
- `directive-reading`: a binding with more than one source path.
- `user-manual`: the description with an example.

## Impact

- `annotations`: the type of `Map.source`, or a new member.
- `spi`: a goal has one source today. This change needs a goal with more than one, or one goal for each argument. This is probably an extension of the architecture, and the design must examine it first.
- `processor`: the resolution of the source paths, the selection of the named method, and the messages.
- A check for source properties that nothing reads becomes exact for such a method, because each source is declared.
