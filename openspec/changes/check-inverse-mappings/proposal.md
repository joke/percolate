# Proposal

Status: an idea to remember, recorded on 2026-12-27. The open questions need an answer before the design starts.

## Why

Many mappers have two directions: an entity to a DTO, and the DTO back to the entity. The author writes each `@Map` two times, and nothing verifies that the two methods agree. If one direction forgets a property, or if two values become one, data is lost and no error appears. Percolate knows the plan of both methods, so it can derive the way back and find such a loss when it compiles.

## What Changes

- A method can declare that it is the inverse of a different method of the mapper, for example with `@InverseOf("toDto")`. The name is open.
- Percolate derives the `@Map` lines of the inverse: it exchanges the source and the target of each line.
- An own `@Map` or `@Ignore(target = ...)` at the inverse method wins over a derived one.
- The compilation fails if the way back loses information, and the error names the property and the reason. Reasons are: a property that the first method does not read, two enum constants that become one, and a `using` without a method for the way back.
- An author can accept a loss with an explicit declaration.

Not in this change:

- A proof for methods of the author. Percolate cannot examine their code, so it can only require that a method for each direction exists.
- A generated test for the round trip.

## Open questions

- Is the check also useful without the derived lines, for two methods that the author writes in full?
- How does an author accept a loss? `@Ignore(target = ...)` names a property of the target. `@Ignore(source = ...)` names a property of the source that nothing reads.
- What is the inverse of a `constant`, a `defaultValue`, an `@Ambient` value and a source path with more than one segment?
- Which built-in conversions lose nothing? An `int` to a `String` and back is exact. A date with a `format` without a time is not.
- Which direction must be exact: entity to DTO to entity, or both?

## Capabilities

### New Capabilities

- `inverse-mapping`: the declaration of an inverse method, the derived lines, and the errors for a loss of information.

### Modified Capabilities

- `user-manual`: the description of the inverse and its limits.

## Impact

- `annotations`: a new annotation.
- `spi`: a rule would have to say if it can be reversed without a loss. This is a new fact for each strategy, and a strategy of a third party does not state it.
- `processor`: a check that compares the plans of two methods. Today, each method is examined on its own, so this is an extension of the architecture.
- A check for properties of a source that nothing reads would be the first part of this change. It is also useful without an inverse, so it should be made first.
