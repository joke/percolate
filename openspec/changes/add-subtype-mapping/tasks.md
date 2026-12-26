# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec, matrix row or compile test first, and verify that it fails.

## 1. The declaration

- [x] 1.1 Add `@MapSubtype` and its container `@MapSubtypeList` with Javadoc. Verify that a method with two of them compiles.
- [x] 1.2 Add `DirectiveSink.branch`, and carry the branches through `DirectiveSinkImpl`, `MethodDirectives`, `BindingTree` and `Binding` to `Goal.branches()` (design D2). Verify with unit specs that a branch is no option, also with a named method.
- [x] 1.3 Add the reader of `@MapSubtype`. Verify with a spec that both class names arrive, also for a nested class, and that the service is registered.
- [x] 1.4 Include the branches in the comparison of inherited declarations and in the check for unused declarations. Verify with compile tests for two supertypes with different branches, and for a branch that no strategy uses.

## 2. The rule and its goals

- [x] 2.1 Add `Rule.Kind.BRANCH`, `Premise.branch` and `Premise.otherwise`, and create their goals in `GoalFactory` (design D4). Verify with unit specs that a branch keeps the caller, has only the ambient inputs, and has the nullness of the target.
- [x] 2.2 Refuse a premise `otherwise` without a declaration, with the text of the strategy. Verify with unit specs for parts, a source, a named method and nothing.
- [x] 2.3 Add `BranchCase` to `Structure` (design D3). Verify with unit specs for a source path, an absent source, no source, and a declaration that no value reaches.

## 3. The strategy

- [x] 3.1 Add `ResolveCtx.permittedSubtypes` with reflection in `CompileResolveCtx` (design D5). Verify with specs for a sealed type from source with and without `permits`, a sealed type from a class file, a type that is not sealed, and a compiler without the method.
- [x] 3.2 Add `SubtypeDispatch` with the checks of a branch. Verify with a unit spec for each error of the requirement "A wrong branch is an error".
- [x] 3.3 Add the order and the coverage. Verify with unit specs for a subtype that is declared last, unrelated types, a sealed type below a sealed type, and a sealed class that is not abstract.

## 4. The generated code

- [x] 4.1 Change `Expr.Step` to a list of bodies, with an optional variable, in all places of design D6. Verify that all present specs pass, and that the generated code of the present examples does not change.
- [x] 4.2 Add `BranchCodegen` and render the bodies in `MethodBody`. Verify with unit specs for a body with and without local variables, one read of the source, and names that do not hide a parameter.
- [x] 4.3 Move the parsing of `percolate.switch.style` out of `EnumConversion` into a shared class. Verify that the specs of the enum conversion pass without a change of their expected values.
- [x] 4.4 Render the three forms in `SubtypeDispatch`. Verify with compile tests for `--release` 11, 17 and 21, each with the styles `auto`, `classic` and `arrow`, for a covered sealed source and for a source with an "otherwise". A sealed source needs 17 or later.
- [x] 4.5 Give a helper method the parameters that its bodies use (design D7). Verify with compile tests for a `@Nullable` source with an `@Ambient` value, and with an "otherwise" that reads the source.
- [ ] 4.6 Treat a branch in `ValidateCheckedExceptionsStage` as no lambda. Verify with compile tests for a declared exception, one that is not declared, and one in a null-safe mapping.

## 5. Behaviour and errors

- [ ] 5.1 Add matrix rows for each declared subtype, a subtype of a declared one, a value without a branch and `null`, at the return value, at an element and at a property, for each generated form. Verify that each form gives the same result.
- [ ] 5.2 Add rows for parts as the "otherwise", for `using`, for a used type, and for two methods that call each other through their branches. Verify that the last one is an error.
- [ ] 5.3 Report each branch without a conversion. Verify with a compile test for two missing methods that both pairs are named.
- [ ] 5.4 Verify with a compile test the text and the position of the errors for a missing subtype of a sealed source, for a missing "otherwise", and for an "otherwise" without an effect.
- [ ] 5.5 Verify with a test that a subtype that is added after the mapper was compiled gives an exception, for the `instanceof` form and for the `switch`.
- [ ] 5.6 Verify with a compile test that a branch can name a class that a different annotation processor generates.

## 6. Documentation

- [ ] 6.1 Write the page for `@MapSubtype` with compiled examples, and add it to the navigation. Verify that the example specs and the Antora build pass.
- [ ] 6.2 Update the pages for the structure rule, `using`, the target construction ("a class that percolate cannot create"), the compile-time switches and the SPI, and the list of features in the `README.md`. Verify that the Antora build has no broken link.
- [ ] 6.3 Add `DirectiveSink.branch` to the migration page. Verify that the page names each method that an implementor must add.

## 7. Full verification

- [ ] 7.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 7.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for `DirectiveSink`. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
