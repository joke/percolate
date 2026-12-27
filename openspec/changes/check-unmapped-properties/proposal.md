# Proposal

## Why

Percolate reports each property of a target that nothing sets, and an author cannot change this. It never reports a property of a source that nothing reads. If a class of a library gets a new field, its value is lost and no message appears. Both cases are the same question, "is each property mapped or left out on purpose?", so both need the same mechanism.

## What Changes

- An author selects a level for each side: `ERROR`, `WARN` or `IGNORE`. The defaults are the present behaviour: `ERROR` for the target and `IGNORE` for the source.
- The level comes from the compiler options `percolate.unmapped.target` and `percolate.unmapped.source`. The new annotation `@Unmapped(source = …, target = …)` replaces it for a mapper or for one method. The method wins over the mapper, and the mapper wins over the option.
- The new annotation `@Ignore` names properties that are left out on purpose:

  ```java
  @MapAll
  @Ignore(source = {"person.password", "person.age"})
  @Ignore(target = "version")
  PersonDto map(Person person);
  ```

- One `@Ignore` names one side only. It is repeatable and takes a list.
- `@Ignore` is an error if a name is wrong: the property does not exist, a declaration uses it, or the check never asks for it. This does not depend on the level.
- For the source, percolate checks each parameter and each source of a `@MapAll`. It asks only for data: a field that the generated code can read, or an abstract accessor. It does not ask for a calculated value, such as `getFullName()` without a field.
- A property that an object cannot be made without stays an error at each level.
- **BREAKING** (not in a release yet): `@Ignore(target = …)` replaces `@Unset`, which is removed.

Not in this change:

- More than one source for `using`. See the proposal `call-methods-with-several-sources`. This change does not need it.
- A check of an object that a path only goes through, such as `customer` in `order.customer.id`. The manual shows how to check it.
- A look into a method of the author. If a method gets a complete object, all of its properties count as read.
- A level for a constant of an enum or for an entry of a `Map`.

## Capabilities

### New Capabilities

- `unmapped-properties`: the levels for both sides, where they come from, what counts as a property of a source, when it is read, and the rules for `@Ignore`.

### Modified Capabilities

- `target-construction`: the level for a property without a supply, and `@Ignore` in place of `@Unset`.
- `equal-name-mapping`, `subtype-mapping`, `mapper-discovery`: `@Ignore` in place of `@Unset`.
- `directive-reading`: the readers of the two annotations, and the reading of a mapper type.
- `processor-options`: the two options.
- `behaviour-matrix`: rows for each level and side.
- `user-manual`: a page for both sides, with the hint for an object that a path goes through.

## Impact

- `annotations`: `Unmapped` and `Ignore` are new. `Unset` is removed.
- `spi`: a reader of declarations can also read the mapper type. `DirectiveSink` gets the levels and the ignored sources, and its method `unset` gets a different name.
- `processor`: the check of the source is new and runs before the search. The check of the target uses the level.
- `strategies-builtin`: the readers.
- The generated code does not change with the default levels.
- There is no new dependency.
