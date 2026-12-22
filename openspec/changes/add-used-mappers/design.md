# Design

## Context

See proposal.md for the motivation. This change depends on `resolve-generic-signatures`. These facts control the design:

- `MethodCallBridge` renders a call through `MethodCandidate.receiver`. The receiver expression is read during the expansion, before the members of the class get their names.
- `SpecDeduplicator` compares the label, the output type and the ports of an operation. It does not see the receiver.
- The plan extraction breaks a tie between equal costs by creation order.
- `GenerateStage` resolves the component model before it builds the class, and stops if there is a problem.
- Percolate is an `isolating` processor in Gradle.

## Goals / Non-Goals

**Goals:**

- Keep the graph engine free of knowledge about used types.
- Use one shape for the fields and the wiring constructor in each component model.
- Keep the generated code free of a runtime dependency.

**Non-Goals:**

- Shared instances in the `default` model. Mappers have no state of their own.
- A public extension point for the wiring.

## Decisions

This is not a shift in the architecture. Used methods are additional candidates in an index that already exists.

```mermaid
flowchart LR
    U["@Mapper(uses)"] --> DU[used type discovery<br/>validation, cycles, field names]
    DU --> I[callable method index<br/>own methods, then used methods]
    I --> X[ExpandStage<br/>no change]
    X --> G[GenerateStage]
    DU --> G
    M[component model] --> G
    G --> C[fields and constructors]
```

### D1: Two constructors, no factory

The `default` model generates this class:

```java
public class OrderMapperImpl implements OrderMapper {
    private final CustomerMapper customerMapper;

    public OrderMapperImpl() {
        this(new CustomerMapperImpl());
    }

    public OrderMapperImpl(CustomerMapper customerMapper) {
        this.customerMapper = customerMapper;
    }
}
```

The other models generate only the second constructor, with their annotations. The fields and the method bodies are the same in all models. A user without a DI framework can supply a different instance, for example in a test.

Alternatives:

- **Create the instance in the field initializer**: rejected. The class then has a different shape for each model, and a user cannot supply an instance.
- **One generated factory for all mappers**: rejected. It depends on all mappers, so percolate must become an `aggregating` processor. It also cannot access package-private mappers in other packages.
- **A lookup such as `Mappers.get(...)`**: rejected. It needs reflection and a runtime library.

A later change can add a factory on top of the constructor with parameters.

### D2: A new stage discovers the used types

`DiscoverUsedTypesStage` runs before `DiscoverCallableMethodsStage`. A thin reader gets the types from the annotation mirror, because a class value cannot be loaded during compilation. The reader is in the package `processor.declaration`, which the architecture rule `engine-reads-no-raw-annotation` exempts, as it does the nullability resolver. The stage validates each type, removes duplicates, and puts a list of `UsedType` values into the `MapperContext`. Each value has the type, the field name and the position of the declaration. All errors are permanent.

### D3: Field names are fixed in discovery

The receiver expression is necessary before the class members are named. Thus the stage allocates the field name from the simple name of the type. `FieldReceiver` renders `this.<name>`, and the `this.` prefix prevents a conflict with a local variable or a parameter. `MemberPlanFactory` reserves these names before it allocates the members that strategies request.

The alternative is a new kind of `MemberRequest`. This was rejected because the constructor must contain all declared types, not only those that the plan uses.

### D4: Discovery applies the precedence

The index contains the methods of the mapper first, then the methods of each used type in order. A method is removed if an earlier method has the same resolved parameter types and return type.

This one rule has three effects:

- The mapper has precedence, as the spec requires.
- `SpecDeduplicator` cannot remove a used method silently. Two operations that it treats as equal come from methods with the same types, and only one of these stays in the index.
- Equal costs resolve in the correct order, because the creation order follows the index order.

The alternative is an additional cost for used methods. This was rejected because a cost can be compensated somewhere else in the plan, so it cannot guarantee a precedence.

### D5: JGraphT finds cycles

The stage reads `uses` of the used `@Mapper` types recursively and builds a directed graph. `CycleDetector.findCyclesContainingVertex` finds a cycle that contains the current mapper. A cycle that contains only other mappers is reported when percolate processes those mappers.

A cycle is an error in each model. Object creation would not end in the `default` model, and constructor injection usually cannot resolve it in the other models.

### D6: The model states who creates the used types

`ComponentModel` gets one method that tells if the generated class creates its used types. Only `default` returns true. `GenerateStage` then checks that each type can be created, and reports the problems as it does for a component model that is not usable. `AssembleMapperType` stays the only owner of the class shape.

The name rule `<Name>Impl` moves to one place, because the wiring now also needs it.

### D7: Refusals point to source that the author can see

A refusal for a missing `@Ambient` value is reported at the call target. A used type can come from a library without source. Thus a refusal for a call on a different receiver is reported at the mapper type, and the message contains the label of the call.

## Risks / Trade-offs

- [The same helper is created more than one time in the `default` model] → Accepted. The instances have no shared state. A user can supply a shared instance through the constructor with parameters.
- [A cyclic domain model needs two mappers that use each other] → The error is clear. The author can put both methods into one mapper.
- [A new method in a used type can change a mapping] → The precedence rule protects each conversion that the mapper declares itself. Gradle recompiles the mapper when a used type changes.
- [The precedence rule ignores `@Ambient`. A method of the mapper with the same types can hide a used method that has a different ambient parameter.] → Accepted as very rare. The author can change the order or the types.
- [The implementation of a used mapper does not exist, because that mapper has an error] → The error of the used mapper is reported. An additional `javac` error about the missing class is possible.
