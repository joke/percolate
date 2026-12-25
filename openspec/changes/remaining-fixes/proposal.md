# Proposal

**Order: 7 of 8, after `accessible-members`.** It contains the defects of the review that no earlier change removes.

## Why

The defects below are independent of the new engine. Each one is small, but each one breaks a valid mapper or accepts a wrong one. If an earlier change removed one of them by accident, only its test stays.

## What Changes

Wrong results and invalid code:
- `java.sql.Date` and `java.sql.Time` as a source: the generated code always throws today.
- `List<String>` to `List<String[]>`, and lists of arrays with generic elements: the generated code does not compile or gives a warning.
- An enum property without an enum method stops the code generation with an internal error.
- Two super-interfaces with the same method stop the processor with an internal error.
- Two mappers `O1.In` and `O2.In` in one package both generate `InImpl`.

Declarations and options:
- An `@Ambient("key")` parameter cannot be used as a source by its name.
- An invalid `format` or `zone` is a compile error. Today, each method of the mapper fails at run time.
- **BREAKING**: an unknown value of an option is a compile error. Today, most options ignore it.
- An option of a third-party strategy gives no warning about an unknown option.

Robustness:
- An exception in a strategy is an error that names the strategy.
- The processor loads on JDK 11 to 13.
- Percolate refuses mapper methods that it does not support, with a reason: generic methods and `void` methods.

## Capabilities

### Modified Capabilities

- `temporal-conversion`: SQL types, and the check of `format` and `zone`.
- `container-expansion`: arrays as elements.
- `enum-conversion`: enums at each place.
- `mapper-discovery`: equal inherited methods, and methods without support.
- `code-generation`: the name of the class for a nested mapper.
- `ambient-parameters`: the name of a source.
- `processor-options`: unknown values, and options of strategies.
- `expansion-strategy-spi`: exceptions of a strategy.
- `processor`: the oldest JDK.

## Impact

- `processor`, `strategies-builtin`. No change for a mapper that works today, except for an invalid value of an option.
- **BREAKING**: the name of the generated class for a nested mapper contains the outer class.
