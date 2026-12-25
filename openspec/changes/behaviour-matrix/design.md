# Design

## Context

- `PercolateCompiler` in `test-foundation` compiles sources with the real processor. It does not run the result. `UsedTypeSpec` shows how to read the generated class files.
- `e2e-test-architecture` permits only examples of the manual as end-to-end tests. This is the reason why no test covers combinations.
- The task `integrationTest` runs specs with the tag `integration`. Pitest does not run them.
- The review of 2026-12-25 used a generator with random mappers. It found the defects, but it is a tool in one style, with random values, and it is not suitable for this repository. The decision against property-based tests stays.

## Goals / Non-Goals

**Goals:**
- One place that shows the difference between the present and the intended behaviour.
- Tables that a reader can check without knowledge of the engine.
- Tables that survive the replacement of the engine and of the SPI.

**Non-Goals:**
- A correction of any difference. This change has no production code.
- Texts of diagnostics. `binding-tree` changes them.
- Reactor. The change that corrects the reactor modules adds rows there, with the same runner.
- Decisions that are open: completeness of a target with `@Unset`, the fixed form of construction, the class of a new container, and `@MapAll`. There is no row for them.
- The recursive container type (`class Cat extends ArrayList<Cat>`). javac does not end for it today, so a row would stop the build. The change that corrects it adds the row.

## Decisions

### D1. The intended behaviour is the structure rule

**Warning: this rule is a shift in the architecture.** Today only the cost decides. This change only writes the rule down as the source of the expected outcomes. `conversion-goals` implements it and makes it a requirement.

For a source type `S` and a target type `T`, the first case that applies is taken. If it has no solution, the mapper is refused, and percolate does not try a later case.

| # | Case | Result |
|---|---|---|
| 1 | `S` and `T` are the same type | use the value, or copy it if it is a container |
| 2 | a method of the author has exactly this pair, including nullness | call it |
| 3 | `S` can be absent | convert the present value; the target accepts absence, or the default applies, or it is refused |
| 4 | `T` is a supertype of `S` | use the value |
| 5 | a method of the author fits as in Java | call the most specific one |
| 6 | both are sequences | map each element, and apply this table again to the pair of elements |
| 7 | only `T` is a container, or `T` is an `Optional` | convert the value and wrap it |
| 8 | only `S` is a sequence | refused |
| 9 | two plain values | the cheapest chain of conversions; two equal chains are refused |

The review proposed to compare the depth of the nesting in case 6 (flatten or wrap). We do not do this. A flattened mapping changes its meaning when a method for the inner list is added: `[C1, C2, C3]` becomes `[C1, C2]`. With the recursion, a pair of types always has one meaning.

**One conflict is known.** `List<C> f(@Nullable A)` gives an empty list for `null`, and `container-expansion` requires it. Case 3 refuses it. The row keeps the behaviour of the present specification. `conversion-goals` must decide it.

### D2. A row holds the expected and the present outcome

```mermaid
flowchart LR
    R[row: source text, argument, expected, today] --> C[compile with the real processor]
    C -->|error in the row itself| F[test fails]
    C -->|error of percolate| X[refused or crash]
    C -->|error in the generated class| I[invalid code]
    C -->|no error| E[run]
    E --> V[value as text, or 'throws' and the exception]
    X --> Q{same as today, or as expected if today is empty}
    I --> Q
    V --> Q
```

The test has one condition: `outcome == (today ?: expected)`. A corrected difference thus fails the test, and the author deletes the value of `today`.

Alternatives:
- `@PendingFeature`: rejected. It applies to a feature method with all its rows, and it does not see that one wrong result changed into a different one.
- A separate file with the known differences: rejected. A reader must then join two places.
- Rows with the present behaviour only: rejected. The table would declare defects as correct.

The name of each iteration contains the case, the expected outcome and the present outcome, so the test report is the list of known differences.

### D3. One runner in `test-foundation`

`MapperRunner` takes the text of the mapper and its types, and the argument as a Java expression. It uses `PercolateCompiler`, loads the class files of the compilation with its own class loader, creates the generated class, calls the method, and gives the outcome as text.

- The source text never names the generated class. If it did, each refused mapper would have a second error, and an error in the row could not be recognised.
- An error counts as "refused" only if the processor reported it. An error of javac in a source of the row fails the test.
- The text of a value is stable: an array and a stream are written as a list, and a `Set` is sorted.
- `MapperRunner` names no strategy, so `test-foundation` stays independent of the strategy modules.
- To recognise an error in the row, the runner first compiles the sources without the processor. javac hides some of its errors once a processor reports one, so the diagnostics of one compilation are not enough.

### D4. The tables are in `strategies-builtin`

The rows test how the built-in strategies work together, and this module owns them. The specs are in the package `io.github.joke.percolate.matrix`, one spec for each requirement of `behaviour-matrix`: structure, absence, place, growth and declarations. They use `where:` tables. The spec for the place combines a table of pairs with a table of places.

`e2e-test-architecture` gets the matrix as a second kind of test. This is an exception to a rule, so the matrix has its own capability with its own limits.

### D5. First rows for the structure

Measured on 2026-12-25 with `c4a9f1b7`. Each mapper has `C c(A)`. The sources are `[A1, A2]` and `[[A1], [A2, A3]]`.

| Source | Target | More methods | Expected | Today, if different |
|---|---|---|---|---|
| `List<A>` | `List<A>` | | `[A1, A2]` | |
| `List<A>`, `Set<A>` | `List<C>` | | `[C1, C2]` | |
| `List<A>` | `C[]` | | `[C1, C2]` | |
| `List<A>` | `List<C>` | `C join(List<A>)` | `[C1, C2]` | `[Cj2]`, the result of `join` |
| `List<A>` | `List<Optional<C>>` | | each element in an `Optional` | |
| `List<A>` | `List<List<C>>` | | `[[C1], [C2]]` | refused |
| `List<A>` | `List<List<A>>` | | `[[A1], [A2]]` | `[[A1, A2]]` |
| `List<A>` | `List<List<C>>` | `List<C> twice(A)` | `[[C1, C1], [C2, C2]]` | |
| `List<List<A>>` | `List<List<C>>` | | `[[C1], [C2, C3]]` | |
| `@Nullable List<List<A>>` | `List<List<C>>` | | refused | `[[C1, C2, C3]]` |
| `@Nullable List<List<A>>` | `@Nullable List<List<C>>` | | `[[C1], [C2, C3]]` | |
| `List<List<A>>` | `List<C>` | | refused | `[C1, C2, C3]` |
| `List<List<A>>` | `List<C>` | `C first(List<A>)` | `[C1, C2]` | |
| `List<List<A>>` | `List<C>` | `List<C> all(List<A>)`, abstract | refused | |
| `List<List<A>>` | `Optional<Set<C>>` | | refused | `Optional[[C1, C2, C3]]` |
| `List<A>` | `Optional<List<C>>` | | `Optional[[C1, C2]]` | |
| `List<A>` | `C`, `Optional<C>` | | refused | |
| `A` | `List<C>`, `Optional<C>` | | one element | |
| `Optional<A>` | `Optional<C>` | | `Optional[C1]` | |
| `Optional<A>` | `Optional<List<C>>` | | `Optional[[C1]]` | |
| `Optional<A>`, `Optional<List<A>>` | `List<C>` | | refused | |
| `List<Optional<A>>` | `List<C>` | | refused | |
| `Set<Integer>` | `List<Long>` | `Set<Long> other(List<Integer>)`, abstract | `[1]` | refused |
| `@Nullable Integer` | `@Nullable Optional<Long>` | | `Optional[1]` | refused |
| `int` | `Number` | | `1` | refused |
| `String` | `Object` | `int length(String)` | the string | its length |

## Measured

Measured on 2026-12-25. Time of `./gradlew :strategies-builtin:integrationTest --rerun --no-configuration-cache --no-build-cache` on a warm Gradle daemon, two runs each: 27 s and 26 s without the matrix, 39 s and 34 s with it. The difference is about 10 s.

| Spec | Rows | Known differences |
|---|---|---|
| `StructureMatrixSpec` | 63 | 19 |
| `AbsenceMatrixSpec` | 71 | 9 |
| `PlaceMatrixSpec` | 34 | 3 |
| `GrowthMatrixSpec` | 22 | 12 |
| `DeclarationMatrixSpec` | 13 | 7 |
| Total | 203 | 50 |

`MapperRunnerSpec` tests the runner and is not a part of the table.

## Risks / Trade-offs

- [Certainty that the nine cases are complete is only medium] → The table shows a gap early. A row without a clear expected outcome stops the work and goes to the author.
- [A row that is "refused" can be refused for a wrong reason] → Each group also has a similar row that returns a value. The texts of the errors have their own tests.
- [The documented examples `toAllTags` and `toRoster` flatten lists, and the matrix expects "refused"] → This change does not touch them, because the present outcome is stated. `conversion-goals` changes the manual and the migration page.
- [`strategies-builtin` gets more integration tests] → One mapper needs milliseconds after the start of javac, and the specs run in parallel. Task 5.1 measures it.
