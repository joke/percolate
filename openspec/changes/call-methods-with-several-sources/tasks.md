# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Compare this plan with the code first, and correct the plan where a name or a rule is different. Write each unit spec or compile test first, and verify that it fails. Compile tests need the task `integrationTest`.

## 1. Checks before the work

- [x] 1.1 Repeat the table of the parameter names in `design.md` with each JDK that the build supports and that is available, and test the incremental Gradle build with an inherited abstract method. Verify by recording both results in `design.md`; stop and ask if a result contradicts design D8.

## 2. Names of compiled classes

- [x] 2.1 Add `ParameterNames` (design D8). Verify with unit specs for a source, a complete `argN` list, a partial one and a method without parameters.
- [x] 2.2 Use it for constructors in `TargetCheck`, with one error for each constructor. Verify with compile tests for `@Map`, `@MapAll` and a written `target = "arg0"`, against a class compiled without `-g`.
- [x] 2.3 Use it for the first segment of a source path. Verify with a compile test for an inherited abstract method that is compiled with `-g`.
- [x] 2.4 Use it for `@Ambient` keys on both sides. Verify with a compile test for the wrong connection of `tenant` and `user` from `design.md`, and with one for a written key.
- [x] 2.5 Document the names of compiled classes, the configuration for Gradle and Maven and the migration note. Verify against the delta of `user-manual` and with the Antora build.

## 3. One selection between methods

- [x] 3.1 Add `Specificity` and use it in `NamedCase`, `MethodFit` and `Overloads`, and use one method for the position in `uses` in `NamedCase` and `RuleNode` (design D5). Verify that all existing compile tests pass without an edit.
- [x] 3.2 Use the selection of `NamedCase` in `PropertyTypes`. Verify with a compile test for the overloaded setter with `map(Pet)` and `map(Duck)`, and with one for an `@Ambient` parameter that accepts the source. Stop and ask if the stage cannot ask the strategies.

## 4. The SPI and the declaration

- [x] 4.1 Add `Goal.hasNamedArguments()` and `Premise.input` with the kind `INPUT` (design D2). Verify with unit specs, and that each `switch` over the kinds handles the new one.
- [x] 4.2 Permit `using` without a `source` in `MapDirectiveReader`, refuse `defaultValue`, `format` and `zone` for it, and adapt the Javadoc of `Map` and `DirectiveSink`. Verify with `MapDirectiveReaderSpec` and a compile test for each refused option.
- [x] 4.3 Emit the premises in `MethodCallBridge`, with a refusal for a method without a mapped parameter. Verify with `MethodCallBridgeSpec` for one, two and mixed `@Ambient` parameters.

## 5. The engine

- [x] 5.1 Derive the named arguments from the binding, keep all inputs, and do not use the implicit source (design D1, D3). Verify with unit specs of `GoalFactory` for a property, a nested target and the return value.
- [x] 5.2 Resolve `INPUT` in `RuleAdmission`, `CallRules`, `GoalFactory` and `PlanBuilder`. Verify with `UsingSpec` for each scenario of the requirements "Without a source the arguments have the names of the parameters" and "Each argument by name is converted on its own".
- [x] 5.3 Select the candidates by names and then the most specific one (design D4), also for an overloaded setter. Verify with a compile test for each scenario of the requirements "The names decide which overloads are candidates" and "The types select between overloads as in Java", for own, inherited and used methods, and with a component model that injects the used type.
- [x] 5.4 Verify the interaction with `@MapSubtype` with a run test for each scenario of the requirement "Only declared branches use the type of the value".
- [x] 5.5 Refuse a call of the method itself, a cycle of two methods, and branches without one source (design D6). Verify with compile tests, and that `BranchCase` does not call the declaration a constant.
- [x] 5.6 Treat the parameters of the named method as read (design D7). Verify with `UnmappedSourceMatrixSpec` for both scenarios of the delta.

## 6. The errors

- [x] 6.1 Give an argument a place of its own in `Spot` and in the chain of an error. Verify with unit specs and a compile test for a missing conversion and a `null` argument.
- [x] 6.2 Write the errors for a missing name, with a similar name or a `source` as the proposal, and the proposal to remove `source` for a method with several mapped parameters. Verify with `UsingSpec` for each scenario of the requirement "A parameter without an equal name is an error".
- [x] 6.3 Refuse an `INPUT` with an unknown name. Verify with compile tests for each scenario of "Unknown names never connect two methods" that has a named method.

## 7. The manual

- [ ] 7.1 Document the new form with a compiled example, its generated output and the comparison with `@Ambient`. Show the overloads for `Pet` and `Duck`, and that `@MapSubtype` selects by the value. Update the pages for `@Map`, several parameters and errors. Verify against the delta of `user-manual` and with the Antora build.

## 8. Full verification

- [ ] 8.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 8.2 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
