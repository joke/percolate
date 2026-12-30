# Tasks

> Start only after `split-extension-roles` and `unify-code-contract` are archived. Check the names in the design first, because both changes are not complete while this plan is written.

## 1. A method for the pair

- [x] 1.1 Write compile tests for a pair with a `@Nullable` method of the author and a conversion of each kind: an enum, a date, a box, and a conversion of a third party. Verify that each one compiles today and must fail after 1.2. Commit them together with 1.2.
- [x] 1.2 Add the rule to `ChainCase` (design D1), and remove the question for the method from `BigNumberConversion`, `TextConversion` and `WidenPrimitive`. Verify with unit specs, with the tests of 1.1, and with `UnfitMethodSpec` without a change.
- [x] 1.3 Add the rule to `structure.adoc`, and the changed behaviour to the migration page with an example and its solutions. Verify with the Antora build.

## 2. The text form of a type

- [ ] 2.1 Add `ResolveCtx.textForm`, and let the component that asks the extensions refuse the goal if there are two (design D2). Verify with unit specs for no form, one and two, and that all callers of the strategies use this component.
- [ ] 2.2 Port `ConstantValue`, `TextConversion`, `NullnessCrossing` and `LiteralValue` of the manual, and remove `FormChoice`, `textForms` and `textFormsOf`. Verify with their specs, and with `TwoTextFormsSpec`.
- [ ] 2.3 Exclude a detour from a text whose target has two forms (design D3), and remove the rest of the exception from `WidenPrimitive`. Verify that `AuthorMethods` has no user and remove it, and that the feature of `TwoTextFormsSpec` for a narrower text passes without a change.

## 3. The null contradiction

- [ ] 3.1 Move both explanations from `NullnessCrossing` into the engine, beside `ResultCheck` (design D4). Verify that `NullContradictionSpec` and `ElementContradictionSpec` pass without a change, and with a compile test without the built-in strategies.
- [ ] 3.2 Give the engine one place for the advice text that `ResultCheck` and the contradiction share. Verify that each text of an error stays equal, with the existing specs.

## 4. The parameters of a method

- [ ] 4.1 Add `CallableSink` and `DirectiveReader.readCallable`, and move `scopeInput` there (design D5). Port `AmbientDirectiveReader`. Ask the readers for the methods of the mapper through it. Verify with the specs of the readers, and that two inherited declarations with a different ambient parameter are still an error.
- [ ] 4.2 Ask the readers for each method that percolate can call, and add `MethodCandidate.getParameters` with `CallParameter`. Verify with unit specs for a method of the mapper and of a used type.
- [ ] 4.3 Port `MethodCallBridge` to the parameters. Verify with its spec, and that it imports no annotation.
- [ ] 4.4 Add a compile test with an annotation of a third party for ambient values: on the mapper method, on a called method of the mapper, and on a method of a used type. Verify that the value arrives in each case.

## 5. `@OnlyByName`

- [ ] 5.1 Add the annotation, `CallableSink.onlyByName` and the reader in `strategies-builtin` (design D6). Leave such a method out of `CallableMethods.producing`. Verify with unit specs, and with compile tests for a method with a body, an abstract one and one of a used type: each is not called because of its types, and is called with `using`.
- [ ] 5.2 Verify with compile tests that a hidden method excludes no conversion, that it is no part of an ambiguity, that `@Reverse` still finds it, and that two inherited declarations with and without it are an error.
- [ ] 5.3 Name the annotation in the error of a method that excludes a conversion. Verify with the pair `int` and `long` beside `@Nullable Long find(Object key)`, and that the error of other calls does not change.
- [ ] 5.4 Document the annotation on the page about conversion methods, with a compiled example, and link it from `structure.adoc`. Verify with the Antora build.

## 6. The documentation

- [ ] 6.1 Correct the page for authors: `readCallable`, the text form, and that a conversion needs no check for a method of the author. Verify with the Antora build.
- [ ] 6.2 Add `textForms`, `textFormsOf` and `scopeInput` to the migration page, before and after, and `@OnlyByName` as a solution for a mapper that no longer compiles. Verify that it names each removed method of the proposal.

## 7. Full verification

- [ ] 7.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 7.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
- A delta cannot change the purpose of a spec. The purpose of `text-conversion` names the route of a method of the author. Refer to `mapping-structure` there.
