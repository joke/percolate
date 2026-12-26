# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Before you start, compare this plan with the code, and correct the plan where a name or a rule is different. Write each unit spec, matrix row or compile test first, and verify that it fails.

## 1. The declaration

- [ ] 1.1 Add `@MapAll` with `target` and `source`, and its container `@MapAllList`, with Javadoc. Verify that a method with two of them compiles.
- [ ] 1.2 Add `DirectiveSink.bindAll`, and carry the fills through `DirectiveSinkImpl` and `MethodDirectives` (design D1). Verify with unit specs that a fill is no bind.
- [ ] 1.3 Add the reader of `@MapAll`. Verify with a spec that both paths arrive, that members that are not written give empty paths, and that the service is registered.
- [ ] 1.4 Include the fills in `declaresMapping` and in the comparison of inherited declarations. Verify with compile tests for a `default` method with a `@MapAll`, and for two supertypes of which only one has it.
- [ ] 1.5 Add `bindAll` to the page for extensions and to the migration page. Verify that both pages name each method of the sink, and that the Antora build passes.

## 2. The resolution of names

- [ ] 2.1 Put the fills into the raw tree of `BindingTree`, and make `Binding.isBuilt()` true for them (design D2). Verify with unit specs for the return value, for a nested target, and for a nested target beside a fill of its parent.
- [ ] 2.2 Resolve the source of each fill: the implicit source, a wrong path, a path to a sequence, two parameters without a `source`, and an `@Ambient` parameter (design D5). Verify with a unit spec for each case.
- [ ] 2.3 Add `EqualNames` and call it from `TargetCheck` (design D3). Verify with unit specs for an open, a declared, an unset, a partly declared and an extra property, for a source with two types, and that the result has no fills.
- [ ] 2.4 Verify with a compile test for each form of construction that the generated class is the same as with a `@Map` for each property in the same order. Include a conversion, an overloaded setter, a `@Nullable` source and an `Optional` step in the path.

## 3. Duplicates and errors

- [ ] 3.1 Report the duplicates of a target in one error (design D4). Verify with compile tests for two parameters, for two paths of one parameter, for both orders, for a type that only one source fits, and for each way to resolve it.
- [ ] 3.2 Extend the error for missing properties with the similar name and with the parameter of the same name. Verify with compile tests for both proposals, and that a duplicate is not reported as missing.
- [ ] 3.3 Report a fill without an effect, the same fill two times, and a fill beside a `@Map` for the same target. Verify with compile tests that each case gives exactly one error, also together with a misspelled name.
- [ ] 3.4 Add the variants of the texts for a sequence and for a target without a form. Verify with compile tests for a `List` as the target, an interface and an enum.
- [ ] 3.5 Give the error for a missing conversion the position of the `@MapAll`. Verify with a compile test that the position is the annotation, and that the text names the source and the target.

## 4. Behaviour

- [ ] 4.1 Add the matrix rows of the spec: each form of construction, one `@Map`, one `@Unset`, a nested target, two sources, and a duplicate with and without its resolution. Verify that each row passes.
- [ ] 4.2 Add rows for `@MapAll` with `@MapSubtype`: a value with a branch, a value without one, and a sealed source with all branches. Verify that the last one is refused.
- [ ] 4.3 Add rows for a class that gets a new property: only in the target, in both classes, and in the second source. Verify that the rows expect "refused", the new value, and "refused".

## 5. Documentation

- [ ] 5.1 Write the page for `@MapAll` with compiled examples, and add it to the navigation after the page for `@Map`. Show the table for new properties of the source and of the target. Verify that the example specs and the Antora build pass.
- [ ] 5.2 Correct each page that says that percolate never maps by name: `getting-started`, `index`, `map-annotation`, `builder-assembly`, `setter-assembly` and `target-construction`. Add the feature to the `README.md`. Verify with a search for "by name" that no wrong statement is left.

## 6. Full verification

- [ ] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.2 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer for `DirectiveSink`. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Correct the purpose of `openspec/specs/directive-reading/spec.md` by hand: it says "Five built-in readers", and a delta cannot change a purpose.
- Archive this change after verification.
- Propose the check for properties of the source that nothing reads as a change of its own.
