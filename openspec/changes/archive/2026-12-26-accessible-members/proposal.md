# Proposal

**Order: 5 of 8, after `binding-tree`.**

## Why

Percolate reads the members of a class at seven places, with three different rules. None of them asks if the generated class can access the member, and none replaces type variables. A Lombok `@Builder` class in a different package gives code that does not compile, `Box<A>` to `Box<B>` gives a box with the wrong content, and `class Order extends BaseEntity<Long>` cannot be mapped at all.

## What Changes

- One query gives the members of a type: only the members that the generated class can access, with inherited members, and with the type arguments of the use in place of type variables.
- Entities with a generic base class and generic beans such as `Page<A>` can be mapped.
- If a property has more than one setter or builder method, percolate uses the one that fits, and not the first one in the source text.
- Private and static methods of a mapper are not conversion methods.
- Percolate refuses a class that it cannot create, with a reason: an abstract class, an inner class, a constructor or an accessor with a checked exception.
- A member with a type that the generated class cannot write is not used.

## Capabilities

### New Capabilities

- `member-access`: which members of a class percolate can use, and with which types.

### Modified Capabilities

- `callable-method-discovery`: private and static methods of the mapper.

## Impact

- `spi`: queries for members in `ResolveCtx`. The generic access to javac types is no longer necessary for a strategy.
- `strategies-builtin`: accessors and forms of construction.
- `processor`: the index of conversion methods.
- Some mappers that compile today change. The migration page lists each case:
  - a property with more than one setter or builder method: the source selects one, or the mapper does not compile;
  - a source path that names a static method, or a field that a class below hides;
  - a private or static method of a mapper or a used type is not a conversion method;
  - a member whose type is not accessible, also if no generated code had to name that type;
  - a generic bean, which gave a wrong value or could not be mapped.
