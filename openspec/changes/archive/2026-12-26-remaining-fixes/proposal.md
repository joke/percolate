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
- A copy of a nested container whose inner nullness differs does not compile (A2).
- A third-party presence type with `Optional` content to a `Mono` does not compile (A3).
- A call of a method with a checked exception does not compile where the call is in a lambda, or the method does not declare the exception (A4).

Declarations and options:
- **BREAKING**: `defaultValue` on a presence target (`Optional`, `Mono`) is ignored today. An absent source now gives the default as the content (A1).
- A missing conversion names a private, static or invisible method that would give it (A5).
- An `@Ambient("key")` parameter cannot be used as a source by its name.
- An invalid `format` or `zone` is a compile error. Today, each method of the mapper fails at run time.
- **BREAKING**: an unknown value of an option is a compile error. Today, most options ignore it.
- An option of a third-party strategy gives no warning about an unknown option.

Robustness:
- An exception in a strategy is an error that names the strategy.
- The processor loads on JDK 11 to 16. The relocated JavaPoet has class file version 61 today.
- Percolate refuses mapper methods that it does not support, with a reason: generic methods and `void` methods.

Tests and specs:
- `percolate-smoke` also runs a reactive mapper (A6).
- A scenario of `plan-extraction` names a blocking read that is a compile error now (A7).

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
- `default-values`: presence targets.
- `reactor-containers`: `Optional` content in a `Mono`.
- `consumer-packaging`: the reactive modules in the smoke module.
- `plan-extraction`: the example of a partial rule.

## Impact

- `processor`, `spi`, `strategies-builtin`, `reactor`, `lib/javapoet`, `percolate-smoke`.
- SPI additions: `CompilerOption` and `ExpansionStrategy.options()`, `Presence.withDefault`, `Premise.deferred()`.
- No change for a mapper that works today, except for an invalid value of an option, `defaultValue` on a presence target, and the name of a nested mapper.
- **BREAKING**: the name of the generated class for a nested mapper contains the outer class.
