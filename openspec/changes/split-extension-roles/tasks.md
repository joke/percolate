# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Compare this plan with the code first, and correct the plan where a name or a rule is different. Write each unit spec or compile test first, and verify that it fails. Compile tests need the task `integrationTest`. Each commit compiles.

## 1. An absent object in a path

- [x] 1.1 Prove design D5 in a prototype: read a segment of a parent that is nullable, that is an `Optional`, and that is both, with a primitive result, an `Optional` result, a recursive getter, and two targets that read one path. Verify that the code compiles and gives `null` for each absent object. Record the result in `design.md`. Stop and ask if it contradicts D5.
- [x] 1.2 Let the search ask for a `PRESENT` rule before a read, and let `PlanBuilder` put the read into its body. Verify with unit specs, and with compile tests for each case of 1.1 and for the parameter with the name `present`.
- [x] 1.3 Remove the code for an absent parent from `SourceReads` and from `Accessor`. Verify that all existing compile tests pass, and that only the names of lambda parameters change in the generated examples.

## 2. The common supertype

- [x] 2.1 Add `Extension` with `options()`, and let `ExpansionStrategy`, `Container`, `TextForm` and `DirectiveReader` extend it. Change each registration to `@AutoService(Extension.class)`, also in the examples of the manual. Do it in one commit with 2.2, because the old loading does not find the new registrations. Verify that `NonNullContent`, which 3.2 removes, is the only other service of the SPI that is registered.
- [x] 2.2 Add the component `Extensions` with one `ServiceLoader` call, and provide `List<Extension>` and the list of each role from it (design D1). Verify with unit specs for a class with one role, with two roles, with an inherited role and without a role, and that both lists of a class with two roles have the same instance.
- [x] 2.3 Change `StrategyGuard` to `ExtensionGuard` for all extensions (design D7). Verify with compile tests in which a sequence, a presence type and a text form throw, and the error names their class.
- [x] 2.4 Call the readers through one component with the guard. Verify with compile tests for a reader that throws in a method, in a method with a body and for the mapper type, and that a second mapper is generated.
- [x] 2.5 Check the options of all extensions at the start, and report an exception, also of a constructor, a class without a role and a container of both kinds. Verify with compile tests for the scenarios "A text form with an option", "Before the first mapper", "Only the common interface" and "Both kinds".

## 3. Containers

- [ ] 3.1 Replace `matches` and `erasure` with `typeName()` (design D4). Verify with the specs of the five built-in containers and of `ResolveCtx`, and with a compile test for a class that extends a container.
- [ ] 3.2 Derive the non-null content from the containers and remove `NonNullContent`. Verify with compile tests for `Optional`, `Mono`, `Flux`, and for a presence type and a sequence of a third party with `percolate.nullness.default=nullable`.
- [ ] 3.3 Rename `Presence.contentNullness` to `acceptsNull`. Verify that the specs of `ValueWrapping` and `PresentValue` pass.

## 4. Accessors and constructions

- [ ] 4.1 Make `Accessor` an interface with `accessors` and `segments`, remove `Accessor.Step`, and port the three accessors. Verify with their specs, and with a compile test for an accessor of a third party on a nullable object.
- [ ] 4.2 Add `Construction` with `constructions`, and port the six forms and `StaticFactory` of the manual. Verify with their specs and that no generated code changes.
- [ ] 4.3 Add `unavailable`, and use it for the error (design D6). Verify with compile tests for both scenarios of `target-construction`.

## 5. Conversions and rules

- [ ] 5.1 Add `ConversionAnswer` and `ConversionStep` (design D3). Verify with unit specs for each input, and that `match` gives a rule of the kind `CONVERT`.
- [ ] 5.2 Make `Conversion` an interface, add `RuleStrategy`, and add the component `Answers` for `GoalSearch` and `NamedCalls`. Verify with unit specs that both roles are asked, and that a refusal of a conversion reaches the error.
- [ ] 5.3 Port the 11 conversions and `LiteralValue` of the manual. Verify with their specs and that no generated code changes.
- [ ] 5.4 Port the 13 strategies for rules, with those of `reactor` and `reactor-blocking`. Verify with their specs.
- [ ] 5.5 Rename `DirectiveReader.read` to `readMethod`. Verify that all readers compile and their tests pass.

## 6. The old interface

- [ ] 6.1 Remove `ExpansionStrategy`, and change the registration spec so that it lists each role. Verify that no source file contains the name, apart from the migration page and `CHANGELOG.md`.
- [ ] 6.2 Add a test class with all roles that can be combined, and a compile test with one class that is a reader and a conversion and reads a table in its constructor. Verify that both compile, and that the table is read one time.
- [ ] 6.3 Change the rule in `EngineEncapsulationRules` to the implementations of `Extension`, with a negative fixture for each role. Verify that each fixture is a violation.

## 7. The documentation

- [ ] 7.1 Write the page for authors again, in the order of the delta of `user-manual`, with a compiled example for each role. Update the table in `spi/README.md`. Verify with the Antora build.
- [ ] 7.2 Add each role to the migration page, before and after, and start with the new registration, because an old one has no effect and gives no message. Verify that it names each removed type, method and service of the proposal.
- [ ] 7.3 Correct the Javadoc in `spi` that names the old interface or the base classes. Verify with a search for the removed names.

## 8. Full verification

- [ ] 8.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 8.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
- A delta cannot change the purpose of a spec. Correct the purpose of `expansion-strategy-spi`, `strategy-refusals`, `source-path-resolution`, `builtin-strategy-unit-tests` and `enum-conversion` directly, because each one names `ExpansionStrategy`.
