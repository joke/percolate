# Proposal

## Why

A frequent task is to take an immutable object, to replace some of its values with those of a patch, and to return a new immutable object. A user interface usually sends each field of a form, so the patch is complete for its part: a `CustomerPatch` has a `firstName` and a `lastName`, and the `Customer` also has an `id`, a `version` and a `status`.

The names of the two objects overlap, because a patch exists to replace values with the same name. This is what works today, checked with compiled mappers:

| Declaration | Result |
|---|---|
| `@MapAll` for `current` and `@MapAll` for `patch` | an error: both supply `firstName` and `lastName` |
| `@MapAll` for `current`, and a `@Map` for each property of the patch | works, with one line for each property |
| the same, with the level `ERROR` for the source | an error: nothing reads `current.firstName`, so each property also needs an `@Ignore` |
| the same, and the author forgets the `@Map` for `patch.surname` | compiles at the default level, and the new last name is lost |

## What Changes

`@MapAll` gets the member `over`, the path of a second object:

```java
@MapAll(source = "patch", over = "current")
Customer apply(Customer current, CustomerPatch patch);
```

It says that `patch` is laid over `current`. The names of the properties decide when percolate compiles the mapper, and no value decides at runtime:

| An open property of the target exists in | Value |
|---|---|
| `patch` and `current` | `patch.x`, always |
| only `current` | `current.x` |
| only `patch` | `patch.x` |
| neither | an error, as today |

- **A `null` is a value.** If `patch.x` is `null`, the target gets `null`. If the target does not accept `null`, the mapper does not compile, as today.
- **The author declares which object wins.** The order of the declarations and parameters still has no effect. Two `@MapAll` that supply the same property stay an error, also if one of them has an `over`.
- **An explicit declaration wins, as today.** This solves a name that is different in the two objects:

  ```java
  @MapAll(source = "patch", over = "current")
  @Map(target = "lastName", source = "patch.surname")
  Customer apply(Customer current, CustomerPatch patch);
  ```

- **No value of a patch is lost.** Each data property of the object at `source` must be read by a declaration of the method, or `@Ignore(source = ...)` must name it. Otherwise the compilation fails, at each level of `@Unmapped`. This applies only to a `@MapAll` with an `over`.
- **A value of the patch that cannot be read is an error.** If the class of the patch has `lastName`, but the generated class cannot use it, percolate does not take `current.lastName` without a message.
- **An `over` without an effect is an error**, if the patch and the other declarations supply all properties. This is the same rule as for each `@MapAll`.
- **A replaced value is not reported.** If a different declaration supplies the target of `current.x`, the check of the source does not report `current.x`. This applies only to the object at `over`.
- **`over` works for a nested target**, for example `@MapAll(target = "address", source = "patch.address", over = "current.address")`. One `@MapAll` still fills one level.
- **Each value has one source.** The usual rules for conversions, copies and `@Unmodifiable` thus apply without a change. A `List` or a `Map` of the patch replaces the complete value.

Not in this change:

- **Delta updates**, in which an absent value means "not changed". If the target can be `null`, nobody can know if an absent value removes the value or was not sent. An author who needs this writes a method for the property and names it with `using`.
- The update of an existing object. The result is always a new object.
- The merge of two collections by a key.

### The manual

A new page, "Merging a change into an object", shows each case with a compiled example and its generated code:

| Case | What the page shows |
|---|---|
| The names overlap | `over`, with `id`, `version` and `status` from the current object |
| One name is different | an additional `@Map`, and the error without it |
| The patch is a complete nested object, such as an `AddressPatch` for `Customer.address` | `@MapAll(source = "current")` and `@MapAll(target = "address", source = "patch")`, without `over` |
| The nested object has more properties than the patch, such as a `country` | `over = "current.address"` for the nested target |
| A property of the patch belongs in a nested object, such as `patch.city` | a `@MapAll` for the other parts of the address, and a `@Map` for `address.city` |
| The patch also has an `id` or a `version` that must not replace the current one | a `@Map` from the current object, and an `@Ignore` for the property of the patch |

The page also says:

- how to select the form: a table from the shape of the patch to the declaration;
- what a `null` in the patch does, and the error if the target does not accept it;
- that a list of the patch replaces the complete list, and that the rules for copies and `@Unmodifiable` apply;
- what occurs if the patch, the current object or both get a new property;
- that `@Ignore(target = "version")` does not keep the current value, because the default of the class then stays;
- that percolate has no delta updates, the reason, and the method with `using` for one property.

The page for `@MapAll` describes the member `over` and refers to the new page from its section about two sources. The page for unmapped properties describes the check of a patch.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `equal-name-mapping`: the member `over`, which object supplies a property, and the errors for `over`.
- `unmapped-properties`: the check of a patch at each level, and the replaced properties that are not reported.
- `directive-reading`: a mapping of equal names with a second object.
- `behaviour-matrix`: rows for a patch.
- `user-manual`: the new page, and the changes of the pages for `@MapAll` and for unmapped properties.

## Impact

- `annotations`: one new member of `MapAll`. This is no break for an author.
- `spi`: `DirectiveSink.bindAll` takes the second path. No release contains this method, so this is no break for an author of a reader.
- `processor`: the resolution of equal names, the check of the source, and the comparison of inherited declarations. These steps run before the search. The search, the strategies and the generated code probably need no change, so this is no shift of the architecture.
- `strategies-builtin`: the reader of `@MapAll`, the new page and its examples.
- A known limit becomes smaller, but it stays: if Lombok runs after percolate, a class can look as if it does not have a property. For a property with equal names, the rule for a value that cannot be read now finds this. For a property with a different name, it does not. The new page must repeat the advice to put Lombok first.
