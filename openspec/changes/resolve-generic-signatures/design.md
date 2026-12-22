# Design

## Context

See proposal.md for the motivation. These facts about the current code control the design:

- No code calls `Types.asMemberOf`. Discovery, the seeder, `MethodCallBridge`, `SelfCallConstraint` and `AssembleMapperType` each read types from an `ExecutableElement`.
- Two mappers that extend one generic base share the same `ExecutableElement` for an inherited method. The element alone cannot identify a call.
- `MethodScope` is a map key. Its identity is the method element.
- `TypeMirror` has no usable `equals`.

## Goals / Non-Goals

**Goals:**

- Resolve a signature in one place, in discovery.
- Make it difficult to read an unresolved type by accident.
- Give the self-call rule the data that it needs when a second receiver exists.

**Non-Goals:**

- A type model of our own. `TypeMirror` stays an opaque token.
- Generic beans and generic methods. See proposal.md.

## Decisions

This is not a shift in the architecture. The same data flows through the same stages, but with resolved types.

### D1: `ResolvedMethod` is a value in the SPI

```java
@Value
public class ResolvedMethod {
    ExecutableElement method;
    @EqualsAndHashCode.Exclude TypeMirror returnType;
    @EqualsAndHashCode.Exclude List<TypeMirror> parameterTypes;
    @EqualsAndHashCode.Exclude List<TypeMirror> thrownTypes;
}
```

The element stays available for names, annotations, modifiers and diagnostic positions. Equality uses the element only, so the identity of `MethodScope` does not change.

Alternatives:

- **Carry an `ExecutableType` next to the element**: rejected. Each reader must then connect parameters and types by index, and it is easy to use the element by accident.
- **Resolve at each reader through `ResolveCtx`**: rejected. Each reader needs the container type, and one missed reader brings the defect back.

### D2: Discovery resolves

`AbstractMethodReader` and `CallableMethodIndexer` call `Types.asMemberOf(containerType, method)`. These classes are already the thin layer that touches the compiler. `MapperShape`, `MethodScope` and `MethodCandidate` carry the result.

```mermaid
flowchart LR
    T["mapper type<br/>BaseMapper&lt;E1, E2&gt;"] --> D[discovery<br/>asMemberOf]
    D --> R[ResolvedMethod]
    R --> S[Seeder<br/>return root and inputs]
    R --> C[MethodCandidate] --> B[MethodCallBridge]
    B -->|call target| K[SelfCallConstraint]
    R --> A[AssembleMapperType<br/>method header]
```

`DirectiveReader.read` keeps its `ExecutableElement` parameter. Readers use annotations and parameter names, not types.

### D3: The call target is the candidate

`OperationSpec.callOf` takes a `MethodCandidate`. The self-call rule applies only if the receiver is `ThisReceiver`, and compares resolved types.

The alternative is to keep the element and to compare its enclosing type with the mapper type. This was rejected because an inherited method has the same enclosing type in each mapper.

### D4: Nullness reads both types

A test with `javac` showed that neither type is sufficient:

| Declaration | Declared type | Resolved type |
|---|---|---|
| `@Nullable T map(S)` with `T = Integer` | carries `@Nullable` | carries nothing |
| `T map(S)` with `T = @Nullable Integer` | carries nothing | carries `@Nullable` |

A position is nullable if one of the two types says so. If not, the null-marked scope of the declaration decides, as it does today. One helper owns this rule, and the seeder and `MethodCallBridge` use it through their existing nullness entry points.

## Risks / Trade-offs

- [A reader of unresolved types stays in the code] → `MapperShape`, `MethodScope`, `MethodCandidate` and the call target no longer expose a bare element, so the compiler finds each reader. Compile tests cover each consumer.
- [`asMemberOf` fails for a method that is not a member of the container] → Only discovery calls it, and only with members of the same container.
- [Third-party strategies do not compile] → Accepted. The change is released as a major version, and the extending page shows the new form.

## Migration Plan

1. In a strategy, replace `candidate.getMethod()` with `candidate.getMethod().getMethod()` for the element, or with the resolved types.
2. Give the `MethodCandidate` to `OperationSpec.callOf`.
