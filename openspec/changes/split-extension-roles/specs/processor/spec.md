# Spec Delta

## MODIFIED Requirements

### Requirement: ProcessorModule
`ProcessorModule` SHALL be a Dagger `@Module` exposing `@Provides` methods that extract collaborators from `ProcessingEnvironment`:
- `Elements` via `getElementUtils()`,
- `Types` via `getTypeUtils()`,
- `Messager` via `getMessager()`,
- `Filer` via `getFiler()`,
- `ProcessorOptions` parsed from `processingEnv.getOptions()`.

`ProcessorModule` SHALL additionally expose:
- a `@Named("discover")` `@Provides` method returning the discover-stage group, and a `@Provides` method returning the full ordered `List<Stage>` consumed by `Pipeline` (the discover group followed by the validation, expansion, dump, and generate stages) in declared order;
- a `@Singleton` `@Provides` method returning the `List<Extension>` with all extensions (loaded once via `ServiceLoader`, sorted by FQN);
- for each role that the engine asks for, a `@Provides` method returning the extensions of this list that have the role, in the same order.

`ResolveCtx` SHALL **not** be Dagger-provided: `ExpandStage` constructs a per-mapper `CompileResolveCtx(elements, types, callableMethods)` at expansion time (binding that mapper's callable-method index), so no `@Provides ResolveCtx` method exists and no `ThreadLocal` backs it.

The `ProcessorModule` class SHALL use `@RequiredArgsConstructor` to replace its manual constructor. The `processingEnvironment` field SHALL be `private final` with no explicit constructor.

#### Scenario: ProcessorModule provides the ordered Stage list
- **WHEN** the Dagger graph requests a `List<Stage>`
- **THEN** the `@Provides` method on `ProcessorModule` returns a list whose elements are, in order, instances of the discover stages (as a group), the duplicate-binding and source-root validation stages, `ExpandStage`, the consumption-rail stage, the realisation renderer, the ambiguity stage, the method-cycle stage, the three dump stages, and `GenerateStage`
- **AND** it contains no stage that interprets a mapping annotation or re-derives a strategy's decision

#### Scenario: ProcessorModule provides the directive readers
- **WHEN** the Dagger graph requests a `List<DirectiveReader>`
- **THEN** the `@Provides` method returns every reader discovered via `ServiceLoader`, in a deterministic order

#### Scenario: ProcessorModule provides all extensions
- **WHEN** the Dagger graph requests a `List<Extension>`
- **THEN** the list contains each extension one time, also one with several roles

#### Scenario: ProcessorModule provides the extensions of a role
- **WHEN** the Dagger graph requests the list of a role
- **THEN** it gets the same instances as in the `List<Extension>`, and there is no second `ServiceLoader` call

#### Scenario: ResolveCtx is constructed per mapper, not Dagger-provided
- **WHEN** the source of `ProcessorModule` is inspected
- **THEN** it declares no `@Provides ResolveCtx` method
- **AND** `ExpandStage.run(...)` constructs a `CompileResolveCtx(elements, types, ctx.getCallableMethods())` per mapper invocation

#### Scenario: ProcessorModule provides ProcessorOptions
- **WHEN** the Dagger graph requests a `ProcessorOptions`
- **THEN** the `@Provides` method on `ProcessorModule` is invoked with the bound `ProcessingEnvironment`
- **AND** it returns a `ProcessorOptions` whose fields reflect `processingEnv.getOptions()`
