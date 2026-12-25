# Tasks

Load the skills `conventions:groovy-coding-conventions`, `conventions:spock-coding-conventions` and `percolate-testing-conventions` before you write code. This change has no production code: **do not change a file below `src/main`, except in `test-foundation`.** If percolate gives an outcome that is not in the design and the intended outcome is not clear from design D1, stop and ask.

## 1. The runner

- [x] 1.1 Add `MapperRunner` to `test-foundation` (design D3). Verify with a spec in `strategies-builtin` that a mapper from `List<A>` to `List<C>` is run and gives its result as text.
- [x] 1.2 Add the outcomes "refused", "invalid code", "crash" and "throws". Verify with one real mapper for each: `List<A>` to `C`, `List<String>` to `List<String[]>`, an enum property without an enum method, and a conversion method that throws.
- [x] 1.3 Fail for an error in the row itself. Verify with a mapper that names a type that does not exist, and expects an exception with the text of javac.
- [x] 1.4 Make the text of arrays, streams and sets stable. Verify with one feature for each.
- [x] 1.5 Verify with a search that `test-foundation` names no strategy module, and that the runner names no type of the engine or the SPI except the processor class.

## 2. Structure and absence

- [x] 2.1 Add the spec for the structure with each row of design D5, and with the name of an iteration as in design D2. Verify that it passes, and that a changed `today` value of one row makes it fail.
- [x] 2.2 Add rows with `Stream` and arrays as a source and as a target for each group of the structure. Record the present outcome where it is different. Verify that the spec passes.
- [x] 2.3 Add the spec for absence: a present and an absent value for `@Nullable` and `Optional`, for a plain value, a list and a nested list, with a target that accepts absence and one that does not. Verify that the scenario "A nested list that can be null" has a row for a return value and for a property.
- [ ] 2.4 Add the rows for `defaultValue`: a present value with the format `dd.MM.yy`, an absent value, and a numeric target. Verify that the row for 1950-06-07 states the present outcome 2050-06-07.

## 3. Place, growth and declarations

- [ ] 3.1 Add the spec for the place, as the product of pairs and places (requirement "The place of a conversion has no effect"). Use at least these pairs: `Integer` to `Long`, `Instant` to `ZonedDateTime`, `A` to `C` with a method, `List<A>` to `List<C>`, and an enum to an enum. Verify that a pair that a place cannot hold is not in the product.
- [ ] 3.2 Add the spec for growth: two container methods, two numeric methods, two date methods, one bean method with a list method and a set method, and a `@Nullable` method beside its non-null twin. Verify each expected outcome against a mapper that has only the one method.
- [ ] 3.3 Add the spec for declarations: exchanged properties, a changed copy, `a` together with `a.x`, a path into a sequence, and `@MapEnum` with an unknown constant. Verify that the spec passes with the present outcomes.
- [ ] 3.4 Verify that no row contains a random value, the present time or the time zone of the computer.

## 4. The rule for end-to-end tests

- [ ] 4.1 Correct the Purpose paragraph of `openspec/specs/e2e-test-architecture/spec.md` by hand, because a delta cannot change it. It must name the behaviour matrix as the second kind of end-to-end test. Verify with `openspec validate behaviour-matrix`. Its two warnings about long requirements come from text that existed before.

## 5. Full verification

- [ ] 5.1 Measure the time of `./gradlew :strategies-builtin:integrationTest --rerun --no-configuration-cache --no-build-cache` before and after this change, and record both numbers in design.md. Stop and ask if the difference is more than one minute.
- [ ] 5.2 Record the number of rows and of known differences for each spec in design.md. Verify the numbers against the test report.
- [ ] 5.3 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 5.4 Commit with `/commit-commands:commit`, signed off, as `test`.
