# Tasks

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. Preparation

- [x] 1.1 Rename `ResolveCtx.isAssignable(TypeMirror, TypeMirror)` to `isAssignableType` in all modules and specs, and change nothing else (design D2). Verify that no call of `isAssignable` has a `TypeMirror`, and that all unit tests pass.
- [x] 1.2 Move `Specificity` to `processor.internal.stages.expand`, inject `Types`, and give it `isSubtype` (design D4), with a `TypeMirror` until group 10. Use it in `Overloads`, `MethodFit` and `NamedCase`, and inject it into `ExpandStage`. Verify with their specs, with a feature for an `int` and a `long` and one for a raw `List` and a `List<A>`, and that no class calls `ctx.types()`.
- [x] 1.3 Make `callableMethods()` non-null, and require the value in `ResolveCtxFactory` (design D6). Remove the checks for `null` in `MethodCallBridge`, `Overloads`, `SourceCheck` and `PropertyTypes`. Verify with their specs and with a compile test of a mapper without a method that can be called.
- [x] 1.4 Remove `typeArgument`, `arrayType`, `isSet` and `isStream`, and their features in the specs of `spi`. Verify that all modules compile.

## 2. The new questions

- [x] 2.1 Add `TypeQuestions`, `MemberQuestions` and `ExtensionQuestions` with the questions that take a `TypeUse`, and let `ResolveCtx` extend them (design D1, D5). The old questions stay in `ResolveCtx`. Leave out `primitiveType`. Verify the default methods with unit specs, and that all modules compile without another change.
- [x] 2.2 Implement `isSameType`, `isAssignableType`, `erasure`, `boxed`, `unboxed`, `typeNamed`, `withArguments`, `asSuper` by name, `permittedSubtypes`, `isNameable` and `textForm` in `CompileResolveCtx`, without a call of an old question. Verify with `CompileResolveCtxSpec`.
- [x] 2.3 Verify `typeNamed` and `withArguments` with a compile test, through a strategy in the test sources: one argument with a `NULLABLE` part, a generic class without arguments, an unknown name, a wrong number of arguments, and a nested class of a generic class.
- [x] 2.4 Add `ConversionStep.from(TypeUse, ...)` beside the old one. Verify with `ConversionStepSpec` that a `NULLABLE` type becomes `NON_NULL`.

## 3. Temporal conversions

- [x] 3.1 Port the package `temporal` and its specs to `typeNamed` and to questions with a `TypeUse`. Give `Labels.conversion` and `Labels.simple` a `TypeUse`, with the same text. Verify with the specs, that no check for `null` is left in the package, and that the compile tests for dates pass without a change of an expected text.

## 4. Texts and values

- [x] 4.1 Change `TextForm` to `TypeUse`, and port `TextForms`, each form, `ConstantValue`, `TextConversion`, and the forms in the test sources and in the manual (`MoneyText`, `LiteralValue`). Verify with their specs, `TwoTextFormsSpec` and the compile tests for texts.
- [x] 4.2 Port the package `value`. Verify with its specs and with the compile tests for defaults.

## 5. Numbers

- [x] 5.1 Change `primitiveType` to give a `TypeUse`, and port the packages `primitive` and `number` with it. Verify with their specs and with the compile tests for numbers.

## 6. Containers

- [x] 6.1 Port the package `container`, with `withArguments` in `Wildcards` and `typeUse` for the bounds in `MapCreation`. Verify with its specs, that a wildcard argument of a map gives the same code, and that a mapper with an annotated bound gets no new warning.

## 7. Assembly and accessors

- [x] 7.1 Change `Member.getTypeVariables` to `TypeUse` in `MemberReader`, and port `BuilderAssembly` with `withArguments`. Verify with the specs and with the compile test of a generic builder from Lombok.
- [x] 7.2 Port the other classes of `assembly` and the package `accessor`, with `typeNamed` in `SideLocatedBuilder`. Verify with their specs, and that `ExtraMethods` asks `kind`.

## 8. Subtypes, enums and method calls

- [x] 8.1 Port the packages `subtype` and `enumconversion`. Verify with their specs, and that each text of an error for `@MapSubtype` stays equal.
- [x] 8.2 Change `CallableMethods.producing` to `TypeUse`, and port `IndexCallableMethods`, `MethodCallBridge`, `Overloads` and `GapText`. Verify with their specs, and that a `@Nullable` method is still found for a `NON_NULL` target.
- [x] 8.3 Port the fixtures and the examples of the manual in the test sources that are left. Verify that `strategies-builtin` asks no question with a `TypeMirror`, in its main and its test sources.

## 9. Reactor modules

- [x] 9.1 Port `reactor` and `reactor-blocking`, and replace `isList`, `isOptional` and `isCollection`. Verify with their unit and compile tests.

## 10. The engine

- [x] 10.1 Port the packages `expand`, `resolve`, `generate` and `validate` of `processor`, and the parameters of `Specificity`. Verify with their specs, that no error text of the compile tests changes, and that no class asks a question with a `TypeMirror`.

## 11. Removal and documentation

- [x] 11.1 Remove each question with a `TypeMirror` from `ResolveCtx`, `types()`, `elements()`, `isList`, `isOptional`, `isCollection` and `ConversionStep.from(TypeMirror, ...)`. Remove them from `FakeResolveCtx`, and correct the Javadoc of `ResolveCtx`, `TypeUse` and `Member`. Verify that all modules compile, and that `ResolveCtx` declares only `callableMethods` and `option`.
- [ ] 11.2 Remove the exception for `ResolveCtx` from `TypeBoundaryRules`. Verify with `:architecture-tests:check` and `checkArchRules` of `spi`, and with a negative fixture in the package of the SPI if the rule needs one.
- [ ] 11.3 Correct `extending.adoc`: the three ways to get a `TypeUse` get `typeNamed`, and the table of the old demand-based SPI names no removed question. Verify with the Antora build, and that no example calls `getType()` to ask a question.
- [ ] 11.4 Add the table of design D1 to the migration page, with one example before and after for a lookup by name and one for `isAssignableType`. Correct the earlier sections that show `TextForm` with a `TypeMirror`. Verify that it names each removed question of the proposal.

## 12. Full verification

- [ ] 12.1 Verify with `git diff` against the start of the change that no expected text and no expected generated code of a compile test changed.
- [ ] 12.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 12.3 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
- `organize-spi-packages` moves the types of the SPI. Start it after this change, because this change adds three.
