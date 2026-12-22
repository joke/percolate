# Tasks

## 1. Declaration and discovery

- [x] 1.1 Verify that `resolve-generic-signatures` is implemented. Load the java, lombok, null-safety, groovy, spock and percolate-testing convention skills before you write code.
- [x] 1.2 Add the member `uses` to `@Mapper` with Javadoc. Verify that the `annotations` module compiles and that existing mappers compile without a change.
- [x] 1.3 Add `DiscoverUsedTypesStage` with its reader, the `UsedType` value and the field names. Verify with unit specs for order, duplicates, and two types with the same simple name.
- [x] 1.4 Add the validation of used types. Verify with compile tests for a primitive type, a generic type and a type that is not accessible.
- [x] 1.5 Add the cycle detection. Verify with compile tests for a self-use, a cycle of two, a cycle of three, and two paths to one mapper.

## 2. Methods of used types

- [x] 2.1 Add `FieldReceiver` in `processor`. Verify with a unit spec that it renders `this.<name>`.
- [x] 2.2 Add the methods of used types to the callable method index with the access rules of the spec. Verify with unit specs for private, static, package-private, protected and inherited methods.
- [x] 2.3 Apply the precedence rule in the index. Verify with unit specs for each scenario of the precedence requirement.
- [x] 2.4 Report a refusal for a used method at the mapper type. Verify with a compile test for a missing `@Ambient` value.

## 3. Class generation

- [x] 3.1 Reserve the field names in `MemberPlanFactory`. Verify with a unit spec for a strategy member that has the same base name.
- [x] 3.2 Generate the fields and the constructor with parameters in `AssembleMapperType`. Verify with compile tests for `spring`, `jakarta`, `javax` and `cdi`.
- [x] 3.3 Move the `<Name>Impl` rule to one place, add the new method to `ComponentModel`, and generate the constructor without parameters for `default`. Verify with a compile test, and run the generated class through both constructors.
- [x] 3.4 Reject types that the `default` model cannot create. Verify with compile tests for a constructor with parameters, an interface, an abstract class, an inner class and a compiled mapper without a no-arg constructor.
- [x] 3.5 Verify that the source of a mapper without `uses` does not change. Use the existing doc example specs as proof.

## 4. Behaviour from end to end

- [x] 4.1 Add end-to-end tests in `strategies-builtin` that run the generated mapper with the built-in strategies. Cover a used mapper, a handwritten helper, a generic base mapper, a list element, an ambient parameter, and used mappers that have used mappers. Verify that they pass.
- [x] 4.2 Add an end-to-end test for precedence: the mapper before a used type, the order of `uses`, the closer return type, and equal costs. Verify that they pass.

## 5. Documentation

- [x] 5.1 Write `processor/src/docs/used-mappers.adoc` with compiled examples and generated output, and add it to `nav.adoc`. Verify that the Antora build succeeds without an unresolved include.
- [x] 5.2 Add used types to `dependency-injection.adoc`, link the new page from `conversion-methods.adoc`, and add the feature to the README. Verify that the Antora build succeeds.

## 6. Full verification

- [x] 6.1 Run `./gradlew check --no-configuration-cache` and verify that it passes without violations. NEVER continue if there are violations.
- [x] 6.2 Commit the completed work with `/commit-commands:commit` and verify that the working tree is clean.

## Workflow follow-up

- Archive the change after the review requirements of the project are satisfied.
