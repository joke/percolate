# Graph Model Spec

## Purpose

This spec defines the bipartite graph model: two `GraphVertex` kinds — `Value` (a typed, nullness-keyed variable; OR over its producers) and `Operation` (an n-ary production; AND over its ports) — joined by `Dep` dependency edges (an edge into an Operation carries the port id it feeds). It covers Value identity and dedup (location + type + nullness), the `Scope` tree with one scope for each element at one target, connected to its parent only through element edges, the `AddValue` / `AddOperation` deltas, and the `MapperGraph` wrapper over the JGraphT `DirectedMultigraph` used by the expansion, plan-extraction, and debug-output stages (`Location`, `AccessPath`, `TargetPath` retained).

## Requirements

### Requirement: ElementLocation case

The processor SHALL define a `Location` implementation `ElementLocation` for phantom container element nodes. `ElementLocation` SHALL carry a single `String name` field that discriminates between scopes within multi-role containers; the default value for single-element-scope containers is the literal string `"element"`. Its `role()` SHALL be `LEAF`.

`ElementLocation` SHALL be a Lombok `@Value` (or equivalent immutable) type. Its `segment()` SHALL return the string `"elem(" + name + ")"` — e.g. `"elem(element)"` for the default name, `"elem(key)"` / `"elem(value)"` for future `Map<K,V>` element scopes.

A no-argument public constructor SHALL be preserved (whether via a static factory or a secondary constructor) that produces an `ElementLocation` with `name = "element"`. This preserves call-site compatibility with existing test fixtures and vertex-construction code that does not yet thread a name.

Two `ElementLocation` instances SHALL compare equal iff their `name` fields are equal.

#### Scenario: ElementLocation carries name
- **WHEN** an `ElementLocation` is constructed with `name = "key"`
- **THEN** `getName()` returns `"key"`
- **AND** `segment()` returns `"elem(key)"`

#### Scenario: ElementLocation default name is "element"
- **WHEN** an `ElementLocation` is constructed via the no-argument factory / constructor
- **THEN** `getName()` returns `"element"`
- **AND** `segment()` returns `"elem(element)"`

#### Scenario: ElementLocation equality by name
- **WHEN** two `ElementLocation` instances are constructed with the same `name`
- **THEN** they are `equal` and have equal `hashCode`s

#### Scenario: ElementLocation inequality by name
- **WHEN** two `ElementLocation` instances are constructed with different `name` strings (e.g. `"key"` vs `"value"`)
- **THEN** they are NOT `equal`

### Requirement: IncomingValues interface
The `IncomingValues` interface SHALL be defined in the SPI package `io.github.joke.percolate.spi` (it is part of the codegen author surface, consumed by `OperationCodegen.render`), exposing the upstream-rendered inputs to an operation's codegen. The interface SHALL declare:

```java
interface IncomingValues {
    CodeBlock single();
    CodeBlock byGroupPosition(int idx);
    CodeBlock byName(String slotName);
    CodeBlock member(String dedupKey);
    String lambdaName(TypeMirror type);
}
```

The processor SHALL supply a concrete `IncomingValuesImpl` in its generate stage that keys the rendered port values by name.

`member` SHALL give the reference to a class-level member that the operation requested. `lambdaName` SHALL give a name for the parameter of a lambda that the codegen writes itself. The name SHALL be different from each other name in the generated method.

#### Scenario: IncomingValues exposes three accessors
- **WHEN** the `IncomingValues` interface is inspected
- **THEN** it declares `single()`, `byGroupPosition(int)` and `byName(String)` for the inputs, all returning `CodeBlock`

#### Scenario: Two lambdas in one method
- **WHEN** a codegen asks for a lambda name two times for the same type
- **THEN** the two names are different, and neither is equal to a parameter of the method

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

### Requirement: AccessPath and TargetPath value types
The processor SHALL define `AccessPath` and `TargetPath` Lombok `@Value` classes wrapping `List<String>` of segments. Each SHALL expose:
- a `getSegments()` accessor returning the segment list,
- a static `of(String segment)` factory building a single-segment path (`TargetPath.of` maps a `null`/empty segment to the empty path),
- a `lastSegment()` accessor returning the final segment, or the empty string when the path is empty,
- equality and `hashCode` by segment-list content,
- a deterministic `toString()` encoding (dot-joined segments).

`AccessPath` and `TargetPath` SHALL be distinct types so that source and target paths cannot be assigned to each other by accident. Multi-segment paths are built from a segment list via the constructor (e.g. `new AccessPath(List.copyOf(segments))`), not by an in-place append.

#### Scenario: A single-segment path is built from its segment
- **WHEN** `AccessPath.of("person")` is invoked
- **THEN** a new `AccessPath` whose `getSegments()` is `["person"]` is returned
- **AND** `lastSegment()` returns `"person"`

#### Scenario: AccessPath and TargetPath are not interchangeable
- **WHEN** an `AccessPath` value is supplied where a `TargetPath` is required
- **THEN** the code SHALL not compile (different types)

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

#### Scenario: Child scope nests in its parent scope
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

### Requirement: MapperGraph is append-only after construction

After the discover and expand stages have populated a `MapperGraph`, no stage SHALL remove vertices or edges from it. `MapperGraph` exposes no removal methods; the invariant is structural rather than enforced at runtime.

Filtering for any downstream consumer (validation, dumping, codegen) SHALL be expressed as a view (`bipartiteView` via `AsUnmodifiableGraph`, a scope-confined `scopeView` via `MaskSubgraph`, or the extracted plan's reachability query) rather than as a destructive mutation.

Over-emitted candidate Operations and unreachable Values SHALL remain in the underlying graph after expansion. The decision whether to render or select them is made at the view / extraction layer.

#### Scenario: MapperGraph exposes no vertex or edge removal
- **WHEN** the public surface of `MapperGraph` is inspected
- **THEN** no method removes a vertex (`Value`/`Operation`) or `Dep` edge

### Requirement: GraphVertex closed hierarchy

The processor SHALL define a vertex interface `GraphVertex` in
`io.github.joke.percolate.processor.graph` with exactly two implementations, `Value` and
`Operation`, both final with package-private constructors so the hierarchy is closed by package
boundary (Java 11; no sealed types). Both use instance identity for `equals`/`hashCode`. The
underlying graph is a single JGraphT `DirectedMultigraph<GraphVertex, Dep>`.

#### Scenario: Exactly two vertex kinds
- **WHEN** the `processor.graph` package is inspected
- **THEN** `Value` and `Operation` are the only types implementing `GraphVertex`, both final, with
  package-private constructors

### Requirement: Value vertex type

`Value` represents a typed variable: it SHALL carry a `Location`, a `Scope`, one
value for its type and its nullness, including the nullness of each type argument, and the ordered list of **refusals** recorded against it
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
on a structurally-valid input, and percolate selected this risk, e.g. a blocking read). It SHALL NOT carry a producing-strategy FQN and SHALL NOT carry a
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
- **WHEN** an Operation that waits for one value of a reactive type is added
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
four components. The nullness SHALL include the nullness of each type argument, at each depth. Nullness is part of identity (under JSpecify, `String!` and `String?` are different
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

#### Scenario: Element nullness gives distinct Values
- **WHEN** two ports with the same name and place declare `List<String>` and `List<@Nullable String>`
- **THEN** two distinct `Value`s exist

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

### Requirement: Graph deltas are AddValue and AddOperation

Graph mutation SHALL be expressed as `AddValue` and `AddOperation` deltas. An `AddOperation` delta
lands atomically: the Operation vertex, its output edge to the produced `Value`, and one port edge
per port (each naming the feeding `Value`, existing or created by an accompanying `AddValue`).

#### Scenario: AddOperation is atomic
- **WHEN** an `AddOperation` delta is applied
- **THEN** after application the Operation has its output edge and exactly one inbound edge per
  declared port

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

### Requirement: Location carries a role

`Location` SHALL expose a `role()` returning its **resolution mode** — one of `FREE` (target values
and conversion intermediates), `ACCESS` (multi-segment source-path values, **produced forward by
target-bound descent** — a base case for expansion that is never re-demanded), `LEAF` (single-segment
source-path parameter roots and container element roots), or `CONSTANT`. The mode SHALL be derivable
from the concrete `Location` (kind plus access-path length): a `TargetLocation` is `FREE`; a
`SourceLocation` is `ACCESS` when its access path has more than one segment and `LEAF` when it has
exactly one; an `ElementLocation` is `LEAF`; a `ConstantLocation` is `CONSTANT`. The work-list
dispatch and the cost base-case rule SHALL be made through `role()`, not through `instanceof` on the
concrete `Location` implementations, so the distinction lives in one place. `ACCESS` SHALL remain
distinct from `LEAF`: only a `LEAF` is a free supply root (a producerless `LEAF` is a base case),
whereas a producerless `ACCESS` is unreachable — a safety distinction the cost base-case rule keeps
even though forward target-bound descent lands every `ACCESS` `Value` with an accessor producer.

#### Scenario: Base case keys off LEAF
- **WHEN** the cost fold determines whether a producerless `Value` is a base case
- **THEN** it consults `value.getLoc().role() == LEAF`, not an `instanceof` chain

#### Scenario: A multi-segment source location reports ACCESS
- **WHEN** a `SourceLocation` with access path `[p, address, street]` reports its `role()`
- **THEN** it returns `ACCESS`

#### Scenario: A single-segment source location reports LEAF
- **WHEN** a `SourceLocation` with access path `[p]` reports its `role()`
- **THEN** it returns `LEAF`

#### Scenario: Each remaining Location implementation reports its mode
- **WHEN** `TargetLocation`, `ElementLocation`, and `ConstantLocation` are inspected
- **THEN** they report `FREE`, `LEAF`, and `CONSTANT` respectively

#### Scenario: ACCESS values are produced forward, not demanded
- **WHEN** a multi-segment `SourceLocation` `Value` exists in the graph
- **THEN** it was landed as an accessor Operation's output by forward target-bound descent — it is never enqueued and expanded — so it carries a producer by construction

### Requirement: MapperGraph SHALL NOT accumulate per-feature collections

`MapperGraph` SHALL expose no collection, field, method, or parameter introduced to serve one feature's
diagnostics or bookkeeping. Anything a feature needs to remember about a demand SHALL be recorded on the
`Value` through the single feature-neutral refusal channel.

#### Scenario: The graph declares no feature-named collection
- **WHEN** `MapperGraph`'s members are enumerated
- **THEN** none is named after an annotation member, a strategy, or a user-facing feature

#### Scenario: A new feature adds no graph member
- **WHEN** a feature needs to remember why a production was unavailable
- **THEN** it records a refusal on the demanded `Value` and adds nothing to `MapperGraph`
