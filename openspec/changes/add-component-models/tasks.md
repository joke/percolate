# Tasks

Load the Java, Groovy, Spock and percolate testing convention skills before you write code.

## 1. Component models

- [ ] 1.1 Add the `ComponentModel` interface and its five implementations in `processor.internal.stages.generate.component`, with the annotations from design D3. Verify with a unit spec for each implementation that checks the token and both annotation lists.
- [ ] 1.2 Provide the models as a `List<ComponentModel>` from `ProcessorModule`, in the order `default`, `spring`, `jakarta`, `javax`, `cdi`. Verify with `ProcessorModuleSpec`.

## 2. Option

- [ ] 2.1 Add the `COMPONENT_MODEL` key to `ProcessorOptions` and declare it in `PercolateProcessor.getSupportedOptions()`. Verify with `PercolateProcessorSpec`.
- [ ] 2.2 Parse the option in `ProcessorOptionsReader`: remove surrounding spaces, ignore case, and return `default` for an absent or empty value. Provide the result as a `@Named("componentModel")` string from `ProcessorModule`. Verify with `ProcessorOptionsReaderSpec` and `ProcessorModuleSpec`.

## 3. Selection and class generation

- [ ] 3.1 Add `ComponentModelResolver` in the `generate` package. It returns the selected model, or reports a permanent error for an unknown token or a missing annotation type. Verify with a unit spec that covers the found model, both errors with their message content, and a model without annotations.
- [ ] 3.2 Call the resolver from `GenerateStage` before the method bodies are built, and stop if there is no model. Verify with `GenerateStageSpec` that nothing is built or written after an error.
- [ ] 3.3 Add the class and constructor annotations of the model in `AssembleMapperType`, after `@Generated`. Verify that the existing generated-output tests pass without a change, because the default output must stay the same.

## 4. Compile tests and manual

- [ ] 4.1 Add the `jakarta.enterprise.cdi-api` and `spring-context` test dependencies to `processor`, with versions in the `dependencies` module. The two inject APIs are already dependencies of `processor`. Verify that `./gradlew :processor:compileTestGroovy --no-configuration-cache` succeeds and that the published POM of `processor` does not change.
- [ ] 4.2 Add an integration spec that compiles one mapper for each model, checks the annotations and their namespace, and writes the output to `build/generated-doc-examples/`. Verify that the spec passes with the `integration` tag.
- [ ] 4.3 Add compile tests for an unknown token and for a missing annotation type. For the missing type, set a compile classpath without Spring. Verify the error text, and that no mapper source is generated.
- [ ] 4.4 Write `processor/src/docs/dependency-injection.adoc` with the output from 4.2 and the limits from the `user-manual` spec, and add it to `nav.adoc`. Verify that the Antora build succeeds and that the page shows no unresolved include.
- [ ] 4.5 Add `percolate.component.model` to the table and body of `compile-time-switches.adoc`, with a link to the new page. Correct the introduction of that page, which says that options change only the generated text or debug output. Verify that the Antora build succeeds.

## 5. Full verification

- [ ] 5.1 Run `./gradlew check --no-configuration-cache` and verify that it passes without violations, including the architecture rules and the mutation thresholds of `processor`. NEVER continue if there are violations.
- [ ] 5.2 Commit the completed work with `/commit-commands:commit` and verify that the working tree is clean.

## Workflow follow-up

- Archive the change after the review requirements of the project are satisfied.
