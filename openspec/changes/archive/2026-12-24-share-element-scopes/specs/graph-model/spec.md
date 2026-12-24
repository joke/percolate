# Spec Delta

## MODIFIED Requirements

### Requirement: Location interface and cases
The processor SHALL define a public `Location` interface in the `graph` sub-package with four implementations:
- `SourceLocation(AccessPath path)` — rooted at a method parameter; the first segment of `path` is the parameter name.
- `TargetLocation(TargetPath path, boolean step)` — rooted at the method return type; an empty path denotes the return-type root itself. `step` is false for a declared target and true for an intermediate value of a conversion at that target.
- `ElementLocation(String name)` — marker for phantom container element nodes; the `name` field discriminates between element scopes within multi-role containers. The default name for single-element-scope containers is `"element"`.
- `ConstantLocation(String raw)` — a literal origin carrying the raw `@Map(constant = "...")` string, deliberately neither source nor target.

All cases SHALL be Lombok `@Value`. The interface SHALL declare:
```java
interface Location {
    Role role();        // resolution mode: FREE | ACCESS | LEAF | CONSTANT
    String segment();   // this location's contribution to GraphVertex.id()
    String slotName();  // the binding/slot name this location binds under
    default boolean isReturnRoot() { return false; }
}
```

`SourceLocation.segment()` SHALL return a stable encoding of the access path's segments. `TargetLocation.segment()` SHALL return a stable encoding of the target path's segments that is different for a declared target and a step. `ElementLocation.segment()` SHALL return the string `"elem(" + name + ")"`. `ConstantLocation.segment()` SHALL return `"const[" + raw + "]"`. The renderer is permitted to use `segment()` as a label fallback for DOT output.

#### Scenario: Empty target path denotes the return-type root
- **WHEN** a `TargetLocation` is constructed with an empty `TargetPath`
- **THEN** the location's text-encoding identifies the return-type root unambiguously (e.g., `[]`)
- **AND** a node with this location is the destination of any chain of target slots produced by a `@Map` directive on the same method

#### Scenario: Multi-segment access path
- **WHEN** a `SourceLocation` is constructed with `AccessPath` of `["person", "address", "street"]`
- **THEN** the location's text-encoding preserves the segment order

#### Scenario: ElementLocation segment includes role
- **WHEN** an `ElementLocation("element").segment()` is invoked
- **THEN** the returned string is exactly `"elem(element)"`
- **WHEN** an `ElementLocation("key").segment()` is invoked
- **THEN** the returned string is exactly `"elem(key)"`

### Requirement: Scope interface and cases
The processor SHALL define a `Scope` interface — declaring `String encode()`, a `default Optional<Scope> parent()`, and a declaration of the scope's **base-case inputs** (a lazy sequence of scope-relative input declarations, each carrying a `Location`, a type, a resolved nullness, a **name**, and a **visibility** of `LOCAL` or `INHERITED`) — with three implementations forming a tree:
- `MapperScope` — the tree root, reserved for mapper-shared elements (e.g. routable methods); it declares no inputs.
- `MethodScope(ExecutableElement method)` — one per abstract mapper method; the scope of that method's Values and Operations; it declares one input per method parameter, named after the parameter.
- `ChildScope` — the scope of one element of a source at one position: its parent scope, the declared path of the target in that scope, and the type and nullness of the element; the child scope of a null-safe mapping also has the source that it stands for. It SHALL NOT know the operations that use it. It declares its single element input.

There SHALL be exactly one input-declaration type and one declaration stream per scope. `Scope` SHALL be plain data: it SHALL NOT accept a nullness-resolving callback, and an input declaration SHALL carry its nullness already resolved.

`Scope` SHALL produce a stable text-encoding (`encode()`) suitable for embedding into `GraphVertex.id()` and DOT cluster names. The input declaration carries only the location, name, visibility, type and nullness; materialising it into a `Value` is the driver's job, done lazily.

#### Scenario: Method scope encodes the method signature
- **WHEN** a `MethodScope` is constructed for an `ExecutableElement` representing `Human map(Person person)`
- **THEN** its text-encoding is a stable string derived from the method name and its parameter type strings (each parameter's `TypeMirror.toString()`, comma-joined — e.g., `map(Person)`) and is identical for repeated invocations

#### Scenario: Child scope nests its owning Operation
- **WHEN** an operation on a container lands
- **THEN** the `encode()` of the child scope includes the text of its parent scope, the path of the target and the element, and no id of an operation
- **AND** its `parent()` is the scope of the operation

#### Scenario: Each scope declares its base-case inputs
- **WHEN** a `MethodScope`, a `ChildScope`, and the mapper-root scope are asked for their input declarations
- **THEN** the method scope yields one declaration per parameter, the child scope yields its single element declaration, and the mapper-root scope yields none

#### Scenario: There is one declaration stream
- **WHEN** the `Scope` interface is inspected
- **THEN** it declares exactly one input-declaration method, and no second stream for named or inherited declarations

#### Scenario: Scope takes no resolver callback
- **WHEN** the `Scope` interface's method signatures are inspected
- **THEN** none accepts a function resolving nullness, and no `Scope` implementation reads an annotation

### Requirement: Value vertex type

`Value` represents a typed variable: it SHALL carry a `Location`, a `Scope`, a
`TypeMirror` type, a `Nullability` nullness, and the ordered list of **refusals** recorded against it
(productions considered and found inadmissible, each carrying an opaque position handle and a message). Type and
nullness are set when the `Value` is created and do not change. `Value` SHALL
NOT carry group labels, directives, codegen, or weight. A `Value` is an OR over its inbound producer
`Operation`s; its refusals are not producers and take no part in the cost fold.

The refusal shape SHALL be feature-neutral: it SHALL name no strategy, annotation, or user-facing concept, and
SHALL be the single channel by which an inadmissible production is remembered.

#### Scenario: Typing is write-once
- **WHEN** the public surface of `Value` is inspected
- **THEN** the type and the nullness are not optional, and no operation changes them

#### Scenario: Value carries no engine bookkeeping
- **WHEN** the public surface of `Value` is inspected
- **THEN** it exposes no group membership, no directive, no codegen, and no weight

#### Scenario: Refusals are not producers
- **WHEN** a `Value` carries both producers and refusals
- **THEN** the cost fold and plan extraction consider only the producers

#### Scenario: The refusal shape names no feature
- **WHEN** the refusal type is inspected
- **THEN** it carries only a position handle and a message, and no field, method, or parameter naming a strategy, annotation, or feature

### Requirement: Operation vertex type

`Operation` SHALL represent a single production (constructor call, accessor, conversion, container
operation, constant), carrying a **human-readable `label`** (the strategy-supplied, fully-typed
production description, e.g. `int→long` or `new Address(int, String)`), its codegen, its weight, an
ordered **port signature** (per port: name, declared type, declared nullness — the former consumer
`Slot` contract), a **totality** flag (`total`/`partial`, where partial means the production may throw
on a structurally-valid input, e.g. the parsing of a text). It SHALL NOT carry a producing-strategy FQN and SHALL NOT carry a
child `Scope`: an element edge connects it to the result that it needs from one. An
`Operation` is an AND over its inputs: it is usable only when every port is fed and the result of its
element edge, if it has one, is available.

#### Scenario: Operation owns the consumer contract
- **WHEN** code generation needs a port's declared type and nullness
- **THEN** it reads the Operation's port signature, never an edge label or a grouping label

#### Scenario: Operation label is the typed production, not a codegen class
- **WHEN** an Operation's `label` is read
- **THEN** it is the strategy-supplied production description (e.g. `int→long`), never a codegen
  lambda's class name
- **AND** the Operation exposes no `strategyFqn`

#### Scenario: Partial production is flagged
- **WHEN** an Operation that parses a text is added
- **THEN** it is flagged `partial`; a total production (e.g. `flatMap`, `[coalesce]`, a constructor)
  is flagged `total` (consumed by `plan-extraction` totality dominance)

#### Scenario: Zero-port Operations are valid
- **WHEN** a constant production is added
- **THEN** it is an `Operation` with an empty port signature and no inbound dependency edges

### Requirement: Dep edge payload

Edges SHALL be `Dep` payload objects with instance identity, carrying no endpoints (topology is
graph-maintained, supplied at mutation time). A `Dep` into an `Operation` SHALL carry the port id it
feeds; a `Dep` into a `Value` (from its producer Operation) carries no port. An **element edge** is a
`Dep` from the result in a child scope into the `Operation` that needs it for each element; it carries
no port and states that it is an element edge. An `Operation` SHALL have at most one element edge. `Dep` SHALL NOT carry
codegen, weight, element scope, or consumer slot. Parallel `Dep`s between one `Value` and one
`Operation` (one per fed port) are permitted and distinguished by port id.

#### Scenario: Port-labelled dependency
- **WHEN** the Value `x:int` feeds both ports of `Range(int low, int high)`
- **THEN** two distinct `Dep` instances connect `x` to the Operation, carrying port ids `low` and
  `high`

#### Scenario: An element edge is not a port
- **WHEN** the port sources of a `map` Operation are read
- **THEN** the result in its child scope is not one of them, and a separate query returns it

### Requirement: Value identity and dedup

`MapperGraph.valueFor(scope, location, type, nullness)` SHALL get-or-create a `Value` keyed by all
four components. Nullness is part of identity (under JSpecify, `String!` and `String?` are different
types): every `Value` has one definite nullness, never resolved per chosen producer. Type-identical
demands dedup to a shared `Value`; type- or nullness-divergent demands are distinct `Value`s.
Expansion-minted conversion intermediates route through the same rule (no per-producer leaf
duplication). A declared target and a step of a conversion have different locations, so they are distinct
`Value`s also with the same type and nullness. The return value of a method, a member or argument of an assembly, and
the result in a child scope are declared; an input of a conversion that has no source yet is a step.

#### Scenario: Type-identical ports share a Value
- **WHEN** two overloaded constructors both declare a port `street:String` with equal nullness
- **THEN** both Operations' port edges originate from the same `Value` instance

#### Scenario: Type-divergent ports get distinct Values
- **WHEN** overloaded constructors declare ports `number:int` and `number:long`
- **THEN** two distinct `Value`s exist and both are independently producible

#### Scenario: A step is not the declared target
- **WHEN** one constructor declares a `Mono<T>`, a second one declares a `Flux<T>` for the same name, and the `Flux<T>` is made from a `Mono<T>`
- **THEN** the declared `Mono<T>` and the step `Mono<T>` are two `Value`s, and the order of the expansion has no effect on which one is declared

### Requirement: Scope tree and child-scope ownership

`Scope`s SHALL form a tree: method scopes under the mapper scope, and element scopes under the scope of the
operations that use them. The graph SHALL have exactly one object for each scope identity. Several `Operation`s can
use one element scope. Exactly one kind of `Dep` crosses a scope boundary: the **element edge**, from a result in a
child scope to an `Operation` in its direct parent scope. Every other `Dep` SHALL stay in one scope.

When an `Operation` that needs a child scope lands, its **return-root** `Value` (the `FREE` demand the
Operation folds for cost) SHALL be minted eagerly, while its **element input** SHALL be a
lazily-materialised `LEAF` source like any other scope input — it is **declared, not force-minted** (see
graph-expansion "Scopes declare base-case inputs uniformly"). The graph SHALL check the rule for
edges between scopes at each mutation.

#### Scenario: Scope-crossing edge is rejected
- **WHEN** a mutation would connect a parent-scope Value directly to a child-scope vertex, or a result to an operation that is not in the direct parent scope
- **THEN** the mutation is rejected by the scope invariant check

#### Scenario: An unreferenced child element input is not minted
- **WHEN** an Operation with a child scope lands but its child plan never sources from the element
- **THEN** the child return-root `Value` exists but no element param-root `Value` is minted

#### Scenario: Two operations use one element scope
- **WHEN** `map` and `flatMap` land for the same element at the same target
- **THEN** one child scope exists, and one element edge goes from it to each of the two operations

#### Scenario: A nested container gives a nested scope
- **WHEN** the elements of a `List<List<T>>` are mapped
- **THEN** the scope of the element `T` has the scope of the element `List<T>` as its parent

### Requirement: MapperGraph wrapper over the bipartite graph

`MapperGraph` SHALL wrap the underlying `DirectedMultigraph<GraphVertex, Dep>`, exposing `valueFor`,
delta application (Applier-only), and read-only views (`bipartiteView` via
`AsUnmodifiableGraph`, `scopeView` via `MaskSubgraph`). `scopeView` SHALL be the only way to select a part of the graph
by scope. It is live, and it does not contain the element edges. It
SHALL NOT store a satisfaction predicate (no `markSat`/`isSat`/`clearSat`): reachability is a derived
query over extraction cost (see `plan-extraction`). It remains append-only after construction:
vertices and edges are never removed; plan selection is a view, not a mutation.

#### Scenario: Append-only mutation surface
- **WHEN** the public surface of `MapperGraph` is inspected
- **THEN** no vertex- or edge-removal operation is exposed

#### Scenario: No stored satisfaction predicate
- **WHEN** the `MapperGraph` surface is inspected
- **THEN** no `markSat` / `isSat` / `clearSat` / SAT-set member is present; reachability is obtained
  from the extracted plan instead

#### Scenario: The view of a scope is live
- **WHEN** a value is added to a scope after the view of that scope was created
- **THEN** the view contains the value, and it contains no vertex of a different scope and no element edge
