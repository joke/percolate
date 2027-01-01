# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on is commit `585bc5b8`.

`ExtraMethods` decides which methods of a builder are no property of the class. It compares two sets of names:

| Set | Content | Question |
|---|---|---|
| `known` | The fields, and for each accessor its name and its property | Does the class know the name of this method? |
| `data` | The fields, and for each abstract accessor its property | Do the methods of the builder cover the class? |

A method is an extra if the builder covers `data` and `known` does not contain the name of the method.

For `String isOpen()`, `propertyOf` gives `isOpen`, because only a `boolean` result makes a getter. So `known` does not contain `open`.

This change is no shift in the architecture. It changes one private rule of one built-in class.

## Goals / Non-Goals

**Goals:**

- If it is not clear whether a method is a property, percolate asks for it and does not drop it.

**Non-Goals:**

- No change of `PropertyNames.getterProperty`, of an accessor or of the SPI.
- No change of `data`. See D2.

## Decisions

### D1: The name without `is` keeps a method as a property

For each accessor with the prefix `is`, the name without it, `PropertyNames.property(name, "is")`, is a guess for the name of a method. The result of the accessor does not matter. A method with such a name is not an extra.

The guess is no evidence that the builder fits the class. The condition "a method of the builder has a name that the class knows, and the methods cover `data`" uses only `known`, which does not change.

```mermaid
flowchart TD
    M["A method of the builder"] --> C{"Has a method the name of a field,<br/>of an accessor or of its property,<br/>and do the methods cover the data?"}
    C -- no --> P[A property]
    C -- yes --> K{"Is its name a field, an accessor,<br/>the property of an accessor,<br/><b>or an accessor without 'is'</b>?"}
    K -- yes --> P
    K -- no --> X[An extra]
```

An extra is silent and a property is not. So a wrong "property" costs the author one `@Ignore`, and a wrong "extra" costs a value. The rule thus selects the property in an unclear case.

The same reason excludes the guess from the evidence. A class has no data and only a derived `public String isOpen()`, and its builder has `open` and `add`. Without the guess, no method of the builder has a name that the class knows, so both are properties. With the guess as evidence, `add` becomes an extra, and `@MapAll` drops its value without a message.

`ExtraMethods.nameWithoutIs` gives the guess for one accessor. It is a method of its own, so `ExtraMethodsSpec` tests it directly.

*Alternative: `@MapAll` supplies each extra for which the source has an equal name.* This would also help for `tag`, but it reverses a requirement of `equal-name-mapping`, and a mapper without a `@MapAll` would still get no message for `open`. Rejected.

*Alternative: keep the rule and write a warning.* A warning for a mapper that loses a value is less than what percolate promises. Rejected.

### D2: `data` does not change

If the builder has only `open` for `String isOpen()`, it does not cover the class, and each of its methods is a property. This can ask for a method such as `tag`, but it loses nothing, and `@Ignore` solves it. The row for this case in `ExtraMethodsSpec` stays.

### D3: The test of a generic Lombok class is a part of this change

The design of `narrow-type-seam` states that a real `@lombok.Builder` on a generic class finds no conversion. This is not true, neither at `585bc5b8` nor at `a8fe1543`, the commit before that change. At `585bc5b8`, 15 shapes of such a class compile with the correct code, 12 of them tested with each order of the two processors. So there is no defect to correct. But no test shows it, because `MemberMatrixSpec` uses a builder that is written by hand. `SameModuleLombokSpec` gets this test.

## Risks / Trade-offs

- [A mapper gets a new error for a method such as `open`] → It compiled only with an unreleased state of 2.0.0. The error names the property and proposes `@Ignore`.
- [A class has `isOpen()` and an unrelated builder method `open`] → The author adds one `@Ignore`. This is the accepted price of D1.
