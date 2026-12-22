# Tasks

## 1. SPI types

- [x] 1.1 Load the java, lombok, null-safety, groovy, spock and percolate-testing convention skills. Verify that they are loaded before you write code.
- [x] 1.2 Add `ResolvedMethod` to `spi` with equality on the element only. Verify with a unit spec.
- [x] 1.3 Change `MethodCandidate` and the call target of `OperationSpec` as in design D1 and D3. Verify that the `spi` unit specs pass.

## 2. Mapper methods

- [x] 2.1 Add compile tests for a mapper with only inherited generic methods, for a generic abstract superclass, and for a generic method with two parameters. Verify that they fail before the fix.
- [x] 2.2 Resolve signatures in `AbstractMethodReader` and carry `ResolvedMethod` through `MapperShape`, `MethodScope`, the seeder and source parameter validation. Verify that the unit specs pass.
- [x] 2.3 Use the resolved return, parameter and exception types in `AssembleMapperType`. Verify that the tests from 2.1 pass.

## 3. Conversion methods

- [x] 3.1 Add compile tests in `strategies-builtin` for a conversion method that is inherited from a generic superclass and from a generic interface. Verify that they fail before the fix.
- [x] 3.2 Resolve signatures in `CallableMethodIndexer`, and use the resolved types in the index and in `MethodCallBridge`. Verify that the tests from 3.1 pass.
- [x] 3.3 Make `SelfCallConstraint` use the receiver and the resolved types. Verify with unit specs for a call on the mapper, a call on a different receiver, and an inherited generic self-call.

## 4. Nullness

- [x] 4.1 Read nullness from the declared type and from the resolved type as in design D4. Verify with compile tests for `@Nullable T`, for a `@Nullable` type argument, and for a null-marked declaration without an annotation, on return and parameter positions.

## 5. Documentation

- [x] 5.1 Add a generic base mapper to `mapper-structure.adoc`, with a compiled example and generated output. Verify that the example spec passes and that the Antora build succeeds.
- [x] 5.2 Update `extending.adoc` and `spi/README.md` where they show a method candidate or a call target. Verify that no page shows the old form.

## 6. Full verification

- [x] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes without violations. NEVER continue if there are violations.
- [x] 6.2 Commit the completed work with `/commit-commands:commit`. Use a `feat!` type with a `BREAKING CHANGE` footer for the SPI change. Verify that the working tree is clean.

## Workflow follow-up

- Archive the change after the review requirements of the project are satisfied.
