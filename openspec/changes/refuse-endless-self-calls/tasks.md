# Tasks

Start only when `bind-only-the-declared-source` is complete.

## 1. Self-call rule

- [x] 1.1 Add compile tests for a container mapping without a conversion: `List` in `strategies-builtin`, and `Flux` in `reactor`. Add the `List<Optional<A>>` case with a conversion. Verify that they fail before the fix.
- [x] 1.2 Add compile tests for valid recursion: a child, a list of children, an `Optional` child, and a child with an `@Ambient` parameter. Verify that only the last one fails before the fix.
- [x] 1.3 Extend `SelfCallConstraint` as in design D1. Verify with unit specs for the parameter, an intermediate, an element, an accessor path and an ambient argument. Verify that the tests from 1.1 and 1.2 pass.
- [x] 1.4 Verify that the error for a missing element conversion names the missing conversion or the two element types. If it names only the self-call, improve the message.

## 2. Cycles between methods

- [x] 2.1 Add compile tests for the `Flux` and `Mono` pair, and for `List<B> l(List<A>)` with `List<B> one(A)`. Expect an error that names both methods. Verify that they fail before the fix.
- [x] 2.2 Add a compile test for a valid pair: `List<V> all(List<N>)` with `V map(N)` where `map` reads `n.kids`. Verify that it compiles.
- [x] 2.3 Add the validation stage as in design D2, and use JGraphT. Verify that the tests from 2.1 and 2.2 pass, and that unit specs cover zero, one and two cycles.

## 3. Documentation

- [x] 3.1 State in `mapper-structure.adoc` which recursion is valid and which is an error. Verify that the Antora build succeeds.

## 4. Full verification

- [x] 4.1 Run `./gradlew check --no-configuration-cache` and verify that it passes without violations. NEVER continue if there are violations.
- [x] 4.2 Commit the completed work with `/commit-commands:commit`. Use a `fix!` type with a `BREAKING CHANGE` footer. Verify that the commit is signed off.

## Workflow follow-up

- Archive the change after the review requirements of the project are satisfied.
