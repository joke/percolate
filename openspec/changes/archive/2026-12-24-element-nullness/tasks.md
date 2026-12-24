# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. Write each compile test first and verify that it fails. Each group leaves `./gradlew check --no-configuration-cache` green and is one commit, signed off.

## 1. One value for a type and its nullness

This group does not change the behaviour. The integration tests and the generated code stay the same.

- [x] 1.1 Add `TypeUse` to the SPI (design D1) with the text for the identity. Verify with unit specs for a declared type, a nested argument, an array, a primitive type, each kind of wildcard, and two equal types with and without an annotation.
- [x] 1.2 Let the resolver give a `TypeUse` with all parts, and use the annotation of a method, field or parameter only for the outermost part. Verify with unit specs for each rule at the depth 1 and 2.
- [x] 1.3 Add the method that reads a type at its declaration to `ResolveCtx` (design D2), with the record of the classes for hidden annotations around it. Verify with `HiddenAnnotationSpec` and with a unit spec for `CompileResolveCtx`.
- [x] 1.4 Replace the pairs in `Port`, `OperationSpec`, `ChildScopeSpec`, `PortType` and both demands, and remove `DeclaredSource`. Change the strategies of the three modules. Verify that their unit specs pass.
- [x] 1.5 Replace the pairs in `Value`, `InputDecl`, `AddValue`, `ChildScopeDecl` and the debug output. Keep the comparisons of today. Verify that all integration tests pass without a change to a test. **Stop and ask if an integration test needs a change.**
- [x] 1.6 Read the type at its declaration in the assembly strategies, the accessors and `MethodCallBridge`, and remove `nullnessOf` and `elementNullness`. Verify with a compile test for both directions of a different mark of the mapper and the target class.
- [x] 1.7 Rewrite "Declaring nullness" in `extending.adoc`. Verify that the example specs and the Antora build pass.

## 2. Content that is never null

- [x] 2.1 Add the service `NonNullContent` to the SPI, load it in `ProcessorModule`, and use it in the resolver (design D3). Verify with unit specs for an explicit `@Nullable`, for a mark and for the option.
- [x] 2.2 Declare `Optional` in `strategies-builtin`, and `Mono` and `Flux` in `reactor`. Verify with compile tests with `percolate.nullness.default=nullable` for `Optional<A>` to `Optional<B>`, `Mono<A>` to `Mono<B>` and `Flux<A>` to `Flux<B>`, each with a `@NonNull` conversion result, and for the error with a result without a mark.
- [x] 2.3 Document the service in `extending.adoc` and remove the limit for a `Flux` from `defaults-and-nullness.adoc`. State there that a conversion method without a mark cannot feed a `Flux` or a `Mono`. Verify that the example specs pass.

## 3. Containers are always copied

- [x] 3.1 Add `ContainerCopy` with the table of design D5, and let `DirectAssign` make no offer for these types. Verify with unit specs for each type, for a type that is not copied, and for the non-null port.
- [x] 3.2 Verify with compile tests for each scenario of "A source container never becomes a target". Compare the complete generated code, and run the generated mapper for the scenario with a change of the source and for the order of a `Set`.
- [x] 3.3 Verify with compile tests for each scenario of "Values that cannot change are passed on".
- [x] 3.4 Give `Container.collect` the target type, and let `ArrayContainer` make an array of this type. Verify with compile tests for each scenario of "An element mapping into an array compiles", without a warning of the compiler in the generated code of the first two.
- [x] 3.5 Verify with compile tests that a copy in a nested position compiles: a nullable `Map` in a list, a nullable `Set` in a list in a list, and an element that is assembled with a list.
- [x] 3.6 Correct the text of `NullablePathSpec` for the passed list, and each other test that compares a passed container. **Stop and ask if a test fails for a different reason than the copy.**
- [x] 3.7 Document the copy in `collections.adoc` with compiled examples, also for the method that passes on a list. Verify that the example specs pass.

## 4. Nullness of elements

- [x] 4.1 Add the nullness part of the relation "fits" to `ResolveCtx` (design D4), and use it for a source, a result and an ambient value. The type part stays as it is. Verify with unit specs for each row of the table in D4.
- [x] 4.2 Give the element in a child scope and each type variable the nullness of the match (design D6). Verify with compile tests for each row of the first table in proposal.md, and compare the complete generated code of the rows that compile.
- [x] 4.3 Verify with compile tests that a null-safe mapping works in an element scope: with a conversion method, with an abstract method of the mapper, with a constructor, in a nested list, and in a `Flux` source.
- [x] 4.4 Add the step for a stream with nullable elements (design D5a). Verify with compile tests for a list, a set, an array, a nested list, the result of a method, and equal nullness, which is a normal copy.
- [x] 4.5 Offer no empty stream and no empty `Mono` for an element of a container (design D7). Verify with compile tests for a nullable inner list, and for a list of lists without a mark with both values of the option.
- [x] 4.6 Change the weights of `StreamOf` (design D8). Verify with compile tests for `String` to `List<String>` and `Set<String>` with `percolate.nullness.default=nullable`, and for the two scenarios of "One value becomes a stream in one step".
- [x] 4.7 Change the text for an element, and add the refusal for a type argument (design D6). Verify the complete text for an element, a `Map`, a nested list, the argument of a method, the result of a method and an ambient value.
- [x] 4.8 Measure the number of operations and the time for the five mappers of `share-element-scopes`, without the option and with `percolate.nullness.default=nullable`, against `main`. Write the numbers into design.md. The limit with the option was exceeded for nested lists; group 9 corrects this.
- [x] 4.9 Document the elements, the method that leaves out `null` elements and the method for a `Map` in `collections.adoc` and `defaults-and-nullness.adoc`, with compiled examples. Verify that the example specs pass.

## 5. Subtypes

- [x] 5.1 Add the question for a supertype to `ResolveCtx` (design D4), with the nullness of the type arguments. Verify with unit specs and with a compile test for `ArrayList<@Nullable A>`, for a class with a fixed element type, and for a class with two type parameters in a different order.
- [x] 5.2 Let a subtype fit in the relation. Verify with compile tests for a class, an interface, `Object` as the target, a wildcard, and `List<Integer>` for `List<Number>`, which is converted.
- [x] 5.3 Keep the assignment of a primitive result and a primitive ambient value. Verify with compile tests for `int` to `Integer`, `Integer` to `int` and `int` to `long`, and that an `int` source for an `Integer` target still generates `Integer.valueOf(…)`.
- [x] 5.4 Use the supertype in `Unifier` and in the projection of `Container` (design D9). Verify with compile tests for `ArrayList<A>` to `List<B>` and for a class that implements `List<A>` to a `Set<B>`.
- [x] 5.5 Render a cast for the result of a lambda that has a subtype, and for an array of a subtype (design D9). The plan was a type argument of `map` in `StreamMap`. Verify with compile tests for `List<List<Integer>>` to `List<List<Number>>`, and for the same nesting with `Optional`, `Set` and `Flux`. `Optional`, `Mono` and `Flux` also need it, so the engine renders it and not one strategy.
- [x] 5.6 Add the weight for the more specific parameter to `MethodCallBridge` (design D10). Verify with compile tests for each scenario of "The method with the more specific parameter wins", in each order of the declarations and with methods of a used type.
- [x] 5.7 Document subtypes in `conversion-methods.adoc`. Verify that the example specs pass.

## 6. Several accessors for one name

- [x] 6.1 Let `SourcePathDescender` give each value of a segment, and continue from each of them (design D11). Verify with unit specs for two types, for equal types and for a path with three segments.
- [x] 6.2 Ask the strategies one time for each source value, and exclude the rivals of an operation that takes over the binding for all of them. Verify with unit specs, and with a compile test for a nullable getter with a non-null field.
- [x] 6.3 Verify with compile tests for each scenario of "Each accessor of a path is a source of the binding", and that a mapper with one accessor generates the same code as before.
- [x] 6.4 Update `nested-paths.adoc` with a compiled example. Verify that the example spec passes.

## 7. Parsing with a format

- [x] 7.1 Offer the parse of `TemporalFormat` and `LegacyTemporalFormat` as a normal conversion (design D12). Verify with compile tests for each scenario of `temporal-conversion`, and that only `reactor-blocking` uses `ofPartial`.
- [x] 7.2 Update `temporal-mapping.adoc` if it names the rule for a partial operation. Verify that the example specs pass.

## 8. Full verification

- [x] 8.1 Complete the migration page: each new compile error with its replacement, the containers that are copied and the class of each copy, a method with a general parameter such as `Object`, and the SPI for authors of strategies. Verify that each replacement is a compiled example.
- [x] 8.2 Correct the Purpose paragraph of the main spec `nullability`, which says that a strategy asks its demand, because a delta cannot change it. Verify with a search for `nullnessOf`, `elementNullness` and `DeclaredSource` in `openspec/specs`, `docs`, `*/src/docs` and `*/src/main`.
- [x] 8.3 Verify that a test exists for each scenario of each delta, and list the tests in the commit message.
- [x] 8.4 Check the plan of `add-using-method` against the new SPI, and record the differences in its design.md.
- [x] 8.5 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [x] 8.6 Commit with `/commit-commands:commit`, signed off, as `feat!` with a `BREAKING CHANGE` footer that names the removed parts of the SPI, the copy of each container and each new compile error.

## 9. The elements of a container that nothing can open

- [x] 9.1 Let an operation that maps an element wait until its source is reachable (design D13). Verify with unit specs for `FollowUpDemands` and `ExpansionLoop`, and with a compile test that limits the operations of two, three and four nested lists with `percolate.nullness.default=nullable`.
- [x] 9.2 Verify with compile tests that a method that accepts `null` still opens a nullable list: as the source, as an element, and with a list or a stream as its result.
- [x] 9.3 Compare the generated code and the errors with the state before this group for the mappers of the measurements, with and without the option. Correct the measurements in design.md, and record the measurements of the lazy search in `expand-lazily`.
- [x] 9.4 Run `./gradlew check --no-configuration-cache` and verify that it passes.

## Workflow follow-up

- Archive this change before `add-using-method` starts.
