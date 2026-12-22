# Design

## Context

See proposal.md for the motivation. These facts about the current code control the design:

- `AssembleMapperType` is the only class that builds the generated type. It adds a fixed `@Generated` annotation and a fixed empty public constructor.
- `GenerateStage` runs last. It skips a mapper that has an error. It changes a thrown exception into a "code generation failed" diagnostic.
- An architecture rule prevents the use of `processor` `internal` packages from other modules.
- `ProcessorOptions` has nine constructor parameters. PMD reports a constructor that has ten. `HelperStyle` is a separate Dagger value for this reason.

## Goals / Non-Goals

**Goals:**

- Keep the graph engine free of DI knowledge.
- Keep `AssembleMapperType` as the only owner of the class shape.
- Keep a clear seam that a later change can publish as an SPI.

**Non-Goals:**

- A public extension point.
- Constructor parameters. The change that adds used mappers will add them.
- Proof that each DI framework accepts the generated class.
- A general mechanism to change the generated class.

## Decisions

### D1: A component model is internal data

`ComponentModel` is an interface in `processor.internal.stages.generate.component`:

```java
public interface ComponentModel {
    String token();
    List<ClassName> typeAnnotations();
    List<ClassName> constructorAnnotations();
}
```

There is one small implementation for each model. `ProcessorModule` provides them as a `List<ComponentModel>`.

This is not a shift in the architecture. The model gives data, and the class generation applies it. This is the same rule that strategies follow with `OperationSpec`.

The interface uses `ClassName` because no model needs annotation members, and because the classpath check in D4 needs a type name.

Alternatives:

- **A public SPI in the `spi` module with `ServiceLoader`**: rejected for now. No third-party model is known, and a published contract is hard to withdraw. To publish the interface later is an additive step.
- **In `strategies-builtin`**: rejected. That module contains strategies for the graph expansion. Component models have no part in the expansion.
- **Give the class builder to the model**: rejected. A model could then break the class shape.
- **An enum**: possible, but Error Prone does not accept a `List` or `ClassName` field in an enum as immutable. The data would become nullable strings, and the seam would be lost.

### D2: The model applies after plan extraction

```mermaid
flowchart LR
    E[ExpandStage<br/>graph engine] --> V[diagnostics and dumps]
    V --> G[GenerateStage]
    O[percolate.component.model] --> R[ComponentModelResolver]
    M[List of ComponentModel] --> R
    G --> R
    R -->|unknown or missing type| D[permanent error<br/>no source written]
    R -->|model| A[AssembleMapperType]
    B[BuildMethodBodies] --> A
    G --> B
    A --> S[Mapper source]
```

`GenerateStage` asks `ComponentModelResolver` for the model before it builds the method bodies. If the resolver reports an error, the stage stops for that mapper. If not, the stage gives the model to `AssembleMapperType`, which adds the annotations after `@Generated`.

The alternative was a new validation stage. It was rejected because the check has one consumer, and that consumer is the class generation. A new stage would also change the pipeline order for no benefit.

One effect is that a mapper with a mapping error does not show a component model error until the mapping error is corrected. This is acceptable.

### D3: Annotations for each model

| Token | Class | Constructor |
|---|---|---|
| `default` | none | none |
| `spring` | `org.springframework.stereotype.Component` | none |
| `jakarta` | `jakarta.inject.Singleton` | `jakarta.inject.Inject` |
| `javax` | `javax.inject.Singleton` | `javax.inject.Inject` |
| `cdi` | `jakarta.enterprise.context.Dependent` | `jakarta.inject.Inject` |

- **Spring** injects through a single constructor without an annotation.
- **CDI** uses `@Dependent`, not the `@ApplicationScoped` of MapStruct. An application scope needs a client proxy. A proxy does not work with a final class (`percolate.classes.final`), and in portable CDI it needs a constructor without parameters. The later change adds constructor parameters. A mapper has no state, so it does not need a shared instance.
- **`javax` and `jakarta`** are separate tokens. Percolate does not select one from the classpath, because then a dependency update could change the generated source.
- The CDI model supports the `jakarta` namespace only.

The facts about the frameworks come from general knowledge. No test in this change confirms them (see D6).

### D4: A wrong selection is an error

An unknown token gives a permanent error that names the token and lists the available tokens. A missing annotation type gives a permanent error that names the type and the model. The check uses `Elements.getTypeElement`. The `generate` packages are inside the permitted boundary for `Elements`.

This is different from the other options. For example, an unknown `percolate.helpers.visibility` becomes `private`. Those options control style, so a fallback is harmless. A wrong component model gives a class that compiles, but the container does not find it and the failure occurs at runtime.

Without the check for a missing type, the user gets a `javac` error in generated code. That error does not name the option.

### D5: The option is a separate Dagger value

`ProcessorOptionsReader` parses the option: it removes surrounding spaces, ignores case, and returns `default` for an absent or empty value. `ProcessorModule` provides the result as a `@Named("componentModel")` string. A tenth field on `ProcessorOptions` would break the PMD parameter limit. This follows `HelperStyle`.

### D6: Test levels

- **Unit specs** test each model, the resolver, and the option parser.
- **Compile tests** run the real processor for each model and examine the generated source. They also write the source for the manual.

No test starts a DI framework. The contract of percolate is that the correct annotations are present. Tests for each framework would cost more than they give. If a framework does not accept the output, or changes its behaviour, a user reports a bug and we correct the model.

The compile tests use the real annotation types of Spring and CDI, so a wrong annotation name fails a test. The versions go in the `dependencies` module and must support Java 11, which is the bytecode level of the project.

## Risks / Trade-offs

- [`@Singleton` in Dagger needs a component with the same scope] → The manual states this requirement.
- [Dagger and Guice do not connect the interface to the generated class] → The manual states that the user writes the binding.
- [A framework does not accept the annotations, or changes its behaviour] → Accepted. We correct the model when a user reports a bug. The correction is small, because a model is only a list of annotations.
- [Each mapper in the compilation reports the same option error] → Accepted. The diagnostic is at the mapper type, as for all other mapper errors.
- [The annotation processor of a different framework must see the generated class] → Annotation processing rounds make generated source available to other processors.
- [New test dependencies can put `jakarta` and `javax` types on the classpath of a test for a missing type] → That test sets its own compile classpath.
