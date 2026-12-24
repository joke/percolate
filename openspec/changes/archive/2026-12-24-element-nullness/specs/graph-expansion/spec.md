# Spec Delta

## ADDED Requirements

### Requirement: One relation decides if a value can be used

The engine SHALL use one relation for the source of a port, the argument of a method, an ambient value and the result of an operation. A value SHALL fit if its type is the demanded type or a subtype, and if its nullness fits, including each type argument. A different relation SHALL NOT exist.

#### Scenario: A subtype feeds its supertype
- **WHEN** a mapper declares `Number m(Integer s)`
- **THEN** the generated code is `return s;`

#### Scenario: A method for the conversion to the supertype
- **WHEN** the mapper also has `default Number conv(Integer i)`
- **THEN** the generated code calls `conv`

#### Scenario: A subtype of a container
- **WHEN** a mapper declares `List<String> m(ArrayList<String> s)`
- **THEN** the compilation succeeds, and the target gets a copy

#### Scenario: Type arguments are invariant
- **WHEN** a mapper declares `List<Number> m(List<Integer> s)`
- **THEN** the generated code converts each element, and does not assign the list

#### Scenario: The argument of a method
- **WHEN** a `List<@Nullable String>` source can reach the target only through `Integer size(List<String> s)`
- **THEN** the compilation fails

#### Scenario: The result of a method
- **WHEN** a method returns `List<@Nullable String>` and the target is a `List<String>`
- **THEN** the compilation fails, and the error names the method

#### Scenario: A subtype with its own nullness
- **WHEN** a null-marked class `Names implements List<@Nullable String>` feeds a `List<String>`
- **THEN** the compilation fails

### Requirement: A primitive result is assigned as in Java

The result of a method and an ambient value SHALL also fit if one type is primitive, Java accepts the assignment, and the nullness fits. A source value SHALL NOT use this rule, because a strategy converts it.

#### Scenario: A primitive result for a wrapper
- **WHEN** `int count(Long s)` feeds an `Integer` target
- **THEN** the generated code is the call without a conversion

#### Scenario: A primitive ambient value for a wrapper
- **WHEN** an `@Ambient int k` feeds the parameter `@Ambient Integer k` of a method
- **THEN** the generated code passes `k`

#### Scenario: A primitive source
- **WHEN** an `int` source feeds an `Integer` target
- **THEN** the generated code contains the conversion of the strategy

### Requirement: Each accessor of a path is a source of the binding

If the accessors of a source path have different types or a different nullness, each of them SHALL be a source value of the binding. The cost of the complete plan SHALL decide. A strategy SHALL see exactly one source for each question.

#### Scenario: A field has the type of the target
- **WHEN** a source has `String getX()` and `public int x`, and the target is `int x`
- **THEN** the generated code reads the field

#### Scenario: A step in the middle of the path
- **WHEN** the path is `a.b`, `a` has a getter and a field with different types, and only the type of the field has `b`
- **THEN** the generated code reads `b` through the field

#### Scenario: A nullable getter and a non-null field
- **WHEN** a source has `@Nullable String getX()` and a non-null `public String x`, and the target is non-null
- **THEN** the generated code reads the field, and no error is reported

#### Scenario: A method accepts one of the sources
- **WHEN** a source has `String getX()` and `public int x`, the target is `Long x`, and the mapper has only the method `Long conv(String s)`
- **THEN** the generated code calls `conv` with the getter, and no ambiguity is reported

#### Scenario: No accessor gives a plan
- **WHEN** no accessor of the path has a conversion to the target
- **THEN** the compilation fails with one error for the target

### Requirement: The elements of a container wait until it can be opened

An operation that maps an element SHALL demand the result for each element only if each of its port sources is reachable: a base case, or the result of an operation whose inputs are all reachable. The engine SHALL first expand all other demands. It SHALL then demand the elements of each waiting operation with a reachable source, and SHALL repeat this until no waiting operation has one. The rule SHALL use no cost, and SHALL change neither the selected plan nor an error.

#### Scenario: A nullable list and no method that opens it
- **WHEN** a `@Nullable List<A>` feeds a `@Nullable List<B>`, and no method accepts the list
- **THEN** the graph contains the elements in the null-safe mapping, and it does not expand them for a direct mapping of the list

#### Scenario: A method that accepts null opens the list
- **WHEN** a mapper declares `List<B> m(@Nullable List<A> s)`, a conversion from `A` to `B`, and `List<A> orEmpty(@Nullable List<A> s)`
- **THEN** the generated code opens the result of `orEmpty` and converts each element

#### Scenario: Nested lists with a nullable default
- **WHEN** a mapper with nested lists is compiled with `percolate.nullness.default=nullable`
- **THEN** a further level of the nesting does not double the number of operations

## MODIFIED Requirements

### Requirement: Each demanded Value is expanded at most once

The work-list SHALL be a FIFO queue of `Value` demands drained one at a time; each delta SHALL be
applied immediately through the `Applier` and each Value SHALL be expanded at most once, guarded by a
visited set keyed on Value identity. There is no per-pass batched snapshot. When the queue is empty, the demands
of the waiting elements whose source became reachable SHALL join it (see "The elements of a container wait until
it can be opened"). Expansion ends when the queue is empty and no such element is left.

#### Scenario: A re-demanded Value is not expanded twice
- **WHEN** two Operations both demand a Value of the same `(scope, location, type, nullness)` identity
- **THEN** that Value is dequeued and expanded exactly once; the second reference reuses the existing
  Value without re-running strategies

### Requirement: Forward target-bound descent walks a directive path

A directive source path SHALL be materialised by **forward, target-bound descent**: when a directive-bound
target is resolved, the driver walks the named path from its scope-input root toward its leaf, and at each
segment dispatches the accessor (`descend`) strategy set for that one segment against the **concrete parent
type read off the `Value` already landed for the previous segment**. The driver SHALL own the walk (segment
sequencing, landing each accessor through the `Applier`, advancing along the path); the per-segment accessor
decision SHALL remain a myopic strategy. A segment's parent type SHALL NEVER be predicted by a separate forward
typing pass or any second strategy dispatch — it is always a lookup off the landed parent `Value`.

When several accessors match one `(parentType, segment)`, the driver SHALL **over-emit** them all, into one
child `Value` for each different type and nullness, SHALL continue the walk from each of these `Value`s, and SHALL
let plan extraction prune by cost; it SHALL NOT select one by
`findFirst`/registration order.

The walk SHALL run before the target's port binds, so each directive's leaf is an in-scope source the target
binds to. A directive-bound target SHALL bind only the leaves descended for **its own** source path, and never a
same-typed sibling source (see "A demand draws only on its declared supply").

#### Scenario: Each segment reads its parent type off the landed Value
- **WHEN** descending `p.address.street`
- **THEN** `getStreet()` is dispatched against the type of the landed `SourceLocation[p, address]` `Value`, not
  against a separately predicted type, and the accessor for `address` is landed before the accessor for `street`

#### Scenario: An ambiguous segment resolves by cost, not registration order
- **WHEN** a segment `x` is realisable both as `getX()` (weight `STEP_GETTER`) and as a public field `x` (weight
  `STEP_FIELD`) with the same type and nullness
- **THEN** both accessor Operations are over-emitted into the same child `Value` and plan extraction selects
  `getX()` by weight — never the first match in `ServiceLoader` order

#### Scenario: Directive-preference routes each target to its own descended leaf
- **WHEN** two directives bind the same target type from different paths `a.foo` and `a.bar`
- **THEN** each target binds to the leaf descended for its own source path, not to whichever same-typed source
  has the lower id

### Requirement: Type-variable ports are sourced by grounding-by-match

When an `OperationSpec` port carries a type variable, the driver SHALL source it by **matching** the port type against the in-scope source `Value`s, or against their supertype of the kind of the port, grounding the variable to each matching source's concrete type and nullness, substituting it across the Operation's output and child scope, and landing one concrete Operation per match through the `Applier`. The driver SHALL NOT enqueue an unbound type. This is the same port-sourcing step as for a concrete port, generalised from exact-type matching to unification; it remains strictly target→source (`never_forward` holds) and over-emit-and-prune.

When a type variable carries a **bound** (see `strategy-refusals`), the driver SHALL consult it before binding the variable and SHALL NOT instantiate a spec for a grounding the bound refuses. A refused grounding SHALL contribute a refusal on the demanded `Value` and no Operation, so it never competes on cost and never reaches code generation. An unbounded variable SHALL behave exactly as before.

#### Scenario: A type-variable port grounds and lands concretely
- **WHEN** the driver sources a `Set<A>` port with a `Set<Person>` source in scope
- **THEN** it grounds `A := Person`, substitutes into the Operation (output and child scope), and lands a concrete `Set<Person> → …` Operation via the Applier
- **AND** it never enqueues a Value typed `Set<A>`

#### Scenario: Grounding-by-match preserves target-driven order
- **WHEN** grounding-by-match sources a type-variable port
- **THEN** the produced concrete inputs are re-demanded target→source like any other port; no forward sweep from sources occurs

#### Scenario: A bound refuses a grounding before it competes
- **WHEN** a bounded variable port is offered a source its bound refuses
- **THEN** no concrete Operation is instantiated for that source, and the bound's refusal is recorded on the demanded `Value`

#### Scenario: An unbounded variable grounds as before
- **WHEN** a variable port carries no bound
- **THEN** every declared or array source type in the widened match set grounds it, unchanged

#### Scenario: A source of a subtype
- **WHEN** the driver sources a `Stream<A>` port and the source is a class that implements `Stream<Person>`
- **THEN** it grounds `A := Person`

#### Scenario: A nullable element
- **WHEN** the driver sources a `Stream<A>` port with a `Stream<@Nullable Person>` source
- **THEN** the element in the child scope is a `@Nullable Person`
