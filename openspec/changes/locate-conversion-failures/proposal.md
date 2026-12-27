# Proposal

Status: an idea to remember, recorded on 2026-12-27. The open questions need an answer before the design starts.

## Why

Percolate converts a `String` to a number, an enum, a `UUID` and other types without a declaration. If a text is wrong, the generated code throws the exception of the JDK, for example `For input string: "abc"`. The message does not say which property or which of 500 elements is wrong. Percolate knows the complete path of each value when it writes the code, so it can say it.

## What Changes

- If a conversion of percolate fails at runtime, the exception names the place: the path of the source, the path of the target, the text and the expected type. The exception of the JDK stays as the cause.
- Only the code of a conversion that can fail changes. A mapper without such a conversion gets the same code as before.
- The generated code uses only types of the JDK, so percolate stays without a runtime dependency.
- A later step can collect all failures of one call, and not stop at the first one.

Not in this change:

- The validation of values, such as a maximum length.
- A place for an exception that a method of the author throws. This is an open question.

## Open questions

- Must the message contain the index of an element, such as `orders[3].quantity`? The generated code uses streams, which have no index. A path without an index, `orders[].quantity`, is much simpler.
- Which exception? A failure is an `IllegalArgumentException` for most types today, and code can depend on it. `NumberFormatException` is a subtype of it.
- The text can be a secret, and the message can go into a log. Is the text shown, or is it an option?
- Is this always on, or an option of the compiler?
- To collect all failures, the mapper needs a place for them. Without a runtime dependency, the author must supply it, for example as an `@Ambient` parameter. Is this a change of its own?

## Capabilities

### New Capabilities

- `conversion-failures`: what a failed conversion reports at runtime, and for which conversions.

### Modified Capabilities

- `text-conversion`: the exception for a text that is no value of the type.
- `user-manual`: the description of the message.

## Impact

- `spi`: a rule already says if it can fail (`Rule.withPartial`). A strategy probably needs no change.
- `processor`: the generation of the code must know the path of a value and enclose a conversion that can fail.
- The generated code becomes longer for each conversion from a text. The size of this effect is not known.
- The mapping of a `Map<String, ...>` to a bean would use the same messages for a missing or a wrong entry.
