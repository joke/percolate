# Design

## Context

`SelfCallConstraint` refuses a call only when the argument is the parameter itself. It has three gaps:

1. The argument can be a new container around an element of the parameter. The bound value is then an intermediate, not the parameter.
2. The constraint does nothing in an element scope, because it accepts only a method scope.
3. It compares each argument with each parameter. An `@Ambient` argument is always the parameter, so a valid self-call is refused.

These results come from the current code:

| Mapper | Generated today |
|---|---|
| `List<B> map(List<A>)`, no conversion | `s.stream().flatMap(a -> this.map(List.of(a)).stream())` |
| `Flux<B> map(Flux<A>)`, no conversion | `s.flatMap(a -> this.map(Flux.just(a)))` |
| `List<B> map(List<Optional<A>>)` with `B conv(A)` | the same recursion, although `conv` is available |
| `Flux<B> f(Flux<A>)` and `Mono<B> m(Mono<A>)` | `m` calls `f`, and `f` calls itself |
| `List<B> l(List<A>)` and `List<B> one(A)` | `l` calls `one`, and `one` calls `l(List.of(s))` |
| `V map(N n, @Ambient String c)` with `n.getOne()` | compile error: degenerate self-call |

```mermaid
flowchart TD
  C[call of a generated mapper method] --> P{demand uses an accessor path?}
  P -- yes --> OK[accept: the input gets smaller]
  P -- no --> E{same shape, and argument is the parameter or an intermediate?}
  E -- yes --> R[refuse at landing]
  E -- no --> L[land, and add an edge to the call graph]
  L --> Y{winning plans contain a cycle?}
  Y -- yes --> X[compile error]
  Y -- no --> G[generate]
```

## Goals / Non-Goals

**Goals:**
- Generated mapper methods do not call each other without an end.
- Valid recursion over a part of the source stays available.

**Non-Goals:**
- A cycle in the data itself, for example a parent that refers to its child.
- Recursion through a handwritten method or a used mapper. The processor cannot see these method bodies.

## Decisions

### D1: The declared source decides if a self-call ends

The change `bind-only-the-declared-source` gives each demand one supply. A self-call ends only when its input gets smaller. A path with an accessor, such as `n.parent`, makes it smaller. The whole parameter does not.

Thus the engine refuses a call of a generated method with the same shape when both conditions are true:
- The demand uses the whole parameter. This is a demand without a source path, or with a path that is only the parameter name. An element scope uses the source of the demand that owns it.
- The argument is the parameter or an intermediate value. The element itself stays allowed.

Arguments that bind by name are not part of the comparison, because an ambient value does not control the recursion.

The rule stays in `SelfCallConstraint`, which is the one mechanism for refusals. The driver gives it the method scope and the supply of the owning demand.

Alternative: refuse each argument that is not read directly from the source. Rejected: this also refuses `this.map(node.getParent().orElseThrow())`, which is valid.

### D2: A validation stage reports cycles between methods of different shapes

The self-call rule compares shapes, so it cannot see `f` and `m`. The engine expands each method alone, so no landing rule can see the cycle.

A new stage reads the winning plan of each method after the expansion. For each call of a generated mapper method where the demand uses the whole parameter, it adds an edge from the caller to the callee. The JGraphT strong-connectivity inspector finds the cycles: each set of methods that call each other is one cycle. The stage reports one error for each cycle at the mapper type, and the error names the methods in the cycle.

This adds a stage, but it is not a shift in the architecture. Validation stages already read the winning plan, and `UsedTypeCycleFinder` already uses the same library for used mappers. `CycleDetector` does not group the cycles, thus it cannot give one error for each cycle without more code.

A landed operation now records its call target, so that the stage can find the calls. The stage follows the arguments of a call to their source. An accessor on the way means that the call does not use the whole parameter.

The error is transient, the same as the error for a missing plan. A later round, for example after Lombok, can give a different plan.

Alternative: let only the stage handle all cases. Rejected: with `List<Optional<A>>`, a valid plan exists, and only a refusal at landing lets it win.

### D3: State of the evidence

A prototype of D1, together with `bind-only-the-declared-source`, gave correct code or a compile error for the first three rows and the last row of the table. All integration suites passed. The other two rows still recursed, so they need D2. The implementation of D2 gives an error for both rows.

## Risks / Trade-offs

- [The stage reports an error although another plan is valid] → The cheapest plan can contain a cycle when a more expensive plan does not. An error is better than a stack overflow. The user can add a direct conversion method.
- [A handwritten method makes the input smaller inside a cycle] → The stage reports an error, although the recursion ends. The user can write the method body as a `default` method. This case is rare.
- [The error for a missing conversion names the self-call] → The candidates of an unrealised mapper can form a cycle, so the error can stop at a value with this refusal. Thus the refusal itself names both types and the conversion that is likely missing.
