# Ambient Parameters Spec

## Purpose

This spec defines `@Ambient`, the parameter annotation that threads a value through a mapper's plan by name
rather than by structural descent: a `DirectiveReader` publishes each annotated parameter as a **named scope
input with inherited visibility**, and a candidate method's annotated parameter is requested through a
`named` premise that the engine answers from the nearest input of that name. The engine knows only that
mechanism and names this feature nowhere. It covers the annotation itself, the reader that owns its meaning,
name-based resolution with type verification, duplicate-name and unresolvable-name reporting, how
`MethodCallBridge` declares `named` premises, and that an `@Ambient` parameter remains an ordinary `@Map` source
root. The reader publishes these inputs for a mapper method and for each method that percolate can call. A
strategy for calls reads no annotation.

## Requirements

### Requirement: The @Ambient annotation

The `annotations` module SHALL ship `io.github.joke.percolate.Ambient`, a `@Documented` annotation with
`@Target(PARAMETER)` and `@Retention(CLASS)`, declaring a single optional member:

```java
String value() default "";
```

An empty `value()` means the binding key is the parameter's own simple name. A non-empty `value()` overrides
the key. The annotation SHALL NOT be applicable to methods, types, or fields.

#### Scenario: The annotation targets parameters only

- **WHEN** `@Ambient` is applied to a method rather than a parameter
- **THEN** the compilation fails with javac's own `@Target` error, before any percolate stage runs

#### Scenario: The default key is the parameter name

- **WHEN** a mapper declares `OrderView map(Customer customer, @Ambient Order order)`
- **THEN** the ambient binding's key is `"order"`

#### Scenario: An explicit value overrides the key

- **WHEN** a mapper declares `OrderView map(Customer customer, @Ambient("ctx") Order order)`
- **THEN** the ambient binding's key is `"ctx"` and no binding is published under `"order"`

### Requirement: @Ambient's meaning is owned by a directive reader

`@Ambient` SHALL be interpreted by a `DirectiveReader` shipped beside the built-in strategies, which publishes
each annotated parameter as a **named scope input with inherited visibility**, for a mapper method and for each method that percolate can call. No class in the
`processor` module and no strategy for calls SHALL read `@Ambient`.

The engine SHALL know only the mechanism — a scope input that carries a name and is visible to descendant
scopes — and SHALL use no term naming this feature in any type, field, method, parameter, or enum constant.

#### Scenario: The reader publishes the parameter as a named inherited input
- **WHEN** the reader processes `OrderView map(Customer customer, @Ambient Order order)`
- **THEN** it publishes the `order` parameter as a scope input named `"order"` with inherited visibility

#### Scenario: The processor module reads no @Ambient
- **WHEN** the `processor` module's sources are inspected
- **THEN** no class imports `@Ambient` or resolves its key

#### Scenario: The engine's vocabulary names no feature
- **WHEN** the engine's goal and binding types are inspected
- **THEN** no type, field, method, parameter, or enum constant is named after this feature

### Requirement: An @Ambient parameter is published for its own subtree and requested by name

An `@Ambient` parameter SHALL play both roles, determined by position rather than by a second annotation:

- **Published** — the reader publishes the parameter as a named, inherited scope input of the method's own
  scope, whether or not an enclosing scope declares the same name.
- **Requested** — a candidate method's annotated parameter is declared as a `named` premise, which the
  engine resolves against the requesting scope's own declarations and then the nearest ancestor's inherited
  declarations.

A top-level mapper method has no enclosing scope, so its `@Ambient` parameters are supplied by the caller and
are pure providers. A method reached from within another method's plan is fed by name from the nearest
enclosing declaration, and a generated method republishes its own parameters for its own subtree. There SHALL be
no provider/consumer annotation split and no scope-kind branch in either behaviour.

Because resolution walks to the **nearest** declaration of the name, a nested `@Ambient` parameter can never
shadow an inherited declaration with a value of a different name; a same-name collision within one signature is
instead governed by "Duplicate ambient keys SHALL be rejected".

#### Scenario: A top-level ambient parameter is a pure provider

- **WHEN** `OrderView map(Customer customer, @Ambient Order order)` is generated
- **THEN** `order` is supplied by the caller and published as a named inherited input of that method's scope
  under the name `"order"`

#### Scenario: A nested ambient parameter is fed from the enclosing declaration

- **WHEN** `map(Customer, @Ambient Order order)` reaches
  `default Address mapAddress(CustomerAddress a, @Ambient Order order)`
- **THEN** `mapAddress`'s `order` premise resolves by name to the enclosing scope's `"order"` declaration
- **AND** the generated call is `mapAddress(customer.getAddress(), order)`

#### Scenario: A generated method republishes its own parameters for its subtree

- **WHEN** an abstract mapper method that declares `@Ambient Order order` is itself generated
- **THEN** `order` is resolvable by name from every `named` premise within that method's own plan

### Requirement: Duplicate ambient keys SHALL be rejected

Two scope inputs of one method published under the same name SHALL be reported as an error naming that name and
the method, positioned at each occurrence after the first. This is the **engine's own** rule about its own scope
inputs, not a rule about `@Ambient`: a name is how a `named` premise selects, so two inputs sharing one make that
selection ambiguous, and the message SHALL name no annotation. It SHALL hold whether the collision arises from
an explicit `value()` colliding with another parameter's own simple name, from two explicit `value()`s that are
equal, or from any other `DirectiveReader` publishing a colliding name.

#### Scenario: Two explicit keys collide

- **WHEN** a mapper declares `Diff map(@Ambient("ctx") Person a, @Ambient("ctx") Order b)`
- **THEN** a duplicate-scope-input error naming `ctx` is reported, positioned at the second parameter

#### Scenario: An explicit key collides with another parameter's name

- **WHEN** a mapper declares `Diff map(@Ambient Person order, @Ambient("order") Order o)`
- **THEN** a duplicate-scope-input error naming `order` is reported

#### Scenario: The message names no annotation

- **WHEN** the reported message is inspected
- **THEN** it speaks of a duplicate scope input, so the same check serves any reader that publishes a name

### Requirement: An unmatched ambient premise SHALL fail loudly

A `named` premise that cannot be sourced SHALL refuse the rule and record a reason,
rather than declining silently. The reason SHALL be recorded by the engine at
the moment of the refusal, and SHALL be rendered by the realisation renderer.

No stage SHALL independently re-derive which candidates a strategy considered in order to produce this
message. The engine SHALL report only about specifications a strategy actually offered, so a candidate no
strategy offers can never produce a diagnostic.

#### Scenario: An unresolvable name is reported
- **WHEN** a rule's `named` premise names a binding no enclosing scope publishes
- **THEN** a diagnostic naming the premise and the binding name is reported

#### Scenario: A candidate no strategy offered produces no diagnostic
- **WHEN** a callable method carrying a named parameter is excluded by every strategy before it is offered
- **THEN** no diagnostic mentions it, because nothing re-walks the candidate index

#### Scenario: No stage re-derives the candidate set
- **WHEN** the validation stages are inspected
- **THEN** none queries the callable-method index to reconstruct what a strategy would have considered

#### Scenario: An unresolvable name is not silently answered by a different producer

- **WHEN** a goal is reachable both by a conversion method with an unresolvable `named` premise and by
  a costlier alternative producer
- **THEN** the refusal is recorded and rendered rather than the costlier alternative being selected silently

### Requirement: An @Ambient parameter is a source only by name

An `@Ambient` parameter SHALL be a source only if a declared source path starts with it, if a method asks for it with its own `@Ambient` parameter, or if a method that `using` names without a `source` has a parameter with its name. It SHALL NOT be the implicit source of a return value, and it SHALL NOT be counted when the implicit source is found (see `graph-expansion`). It SHALL NOT be bound by its type.

#### Scenario: An ambient parameter roots a source path

- **WHEN** a mapper declares

  ```java
  @Map(target = "address",  source = "customer.address")
  @Map(target = "orderRef", source = "order.id")
  OrderView map(Customer customer, @Ambient Order order);
  ```

- **THEN** `orderRef` is produced by descending `order.getId()`
- **AND** `order` is simultaneously published as an ambient binding under key `"order"`

#### Scenario: The source validation accepts an ambient parameter

- **WHEN** a `@Map` source's first segment names an `@Ambient` parameter
- **THEN** the directive is accepted, with no ambient-specific exclusion

#### Scenario: An ambient parameter has the type of the return value

- **WHEN** a mapper declares `String text(UUID id, @Ambient String prefix)` without a directive
- **THEN** the generated method never returns `prefix`

#### Scenario: A method has only an ambient parameter

- **WHEN** a mapper declares `String text(@Ambient String prefix)` without a directive
- **THEN** the compilation fails, because the return value has no source

#### Scenario: A named ambient parameter is the return value

- **WHEN** a mapper declares `@Map(source = "prefix") String text(UUID id, @Ambient String prefix)`
- **THEN** the generated method returns `prefix`

#### Scenario: An ambient parameter is not matched by type in an element scope

- **WHEN** an element goal has the type of an enclosing method's ambient parameter
- **THEN** it does not bind it

#### Scenario: A named method has a parameter with the name
- **WHEN** `map(Customer customer, @Ambient Order order)` declares `@Map(target = "label", using = "label")`, and the mapper has `label(Customer customer, Order order)` without `@Ambient`
- **THEN** the generated code calls `label(customer, order)`

#### Scenario: An ambient parameter with a key of its own
- **WHEN** the parameter is `@Ambient("currency") String code`, and the named method has a parameter `code` without `@Ambient`
- **THEN** the argument is `code`, because a source has the name of the parameter and not the key

### Requirement: Ambient keys depend on declared parameter names

Ambient keying SHALL rely on `VariableElement.getSimpleName()`, exactly as `@Map` source-path roots already
do. A mapper inheriting an abstract method from a **compiled** dependency built without `-parameters`
therefore sees synthesised `arg0`-style names. This SHALL produce a legible failure — an unresolvable-name
refusal or a duplicate-scope-input error naming the synthesised name — rather than silently binding the wrong
value. Repairing the
underlying `-parameters` exposure is out of scope for this capability.

#### Scenario: A synthesised parameter name yields a legible error

- **WHEN** an `@Ambient` parameter's name is only available as `arg0` because its declaring class was
  compiled without `-parameters`, and a consumer expects a meaningful key
- **THEN** the refusal names the binding name the consumer asked for
- **AND** it does NOT bind a differently-named input of a compatible type

### Requirement: MethodCallBridge SHALL emit named premises beside its mapped premises

The `Rule` that `MethodCallBridge` emits SHALL carry one premise per declared parameter, in **declaration order**.
Each `@Ambient` parameter SHALL be a `Premise.named` that carries the binding name of the parameter. For a call that
gets the source, the one parameter without `@Ambient` SHALL be a `Premise.from`. For a goal with named arguments
(`using` without a `source`), each parameter without `@Ambient` SHALL be a `Premise.input`.

The strategy SHALL remain myopic: it SHALL state the type and the binding name and SHALL NOT resolve the
binding, or consult the ambient inputs of the method.

Rendering SHALL emit arguments **positionally in declaration order**. `renderCodegen` SHALL NOT assume a
single input.

#### Scenario: A conversion method with one ambient emits two premises

- **WHEN** `MethodCallBridge` builds a rule for
  `default Price mapPrice(Integer taxFactor, @Ambient Order order)`
- **THEN** the rule carries two premises in declaration order
- **AND** the `taxFactor` premise is a `from` premise
- **AND** the `order` premise is a `named` premise with binding name `"order"`

#### Scenario: Ambient arguments render in declaration order

- **WHEN** the above rule renders
- **THEN** the emitted call is `mapPrice(<taxFactor expression>, order)` with the arguments in declaration
  order
- **AND** the rendering reads each argument by the name of its premise

#### Scenario: An ambient-first signature still renders in declaration order

- **WHEN** a candidate declares its ambient parameter first, e.g.
  `default Price mapPrice(@Ambient Order order, Integer taxFactor)`
- **THEN** the emitted call is `mapPrice(order, <taxFactor expression>)`

#### Scenario: The bridge does not resolve the binding itself

- **WHEN** the source of `MethodCallBridge` is reviewed
- **THEN** it contains no lookup of an ambient input; it only states the type and the binding name

#### Scenario: A call by name with one ambient emits an input premise for each other parameter

- **WHEN** `MethodCallBridge` builds a rule for `default Price mapPrice(Integer factor, Integer discount, @Ambient Order order)`
  and a goal with named arguments
- **THEN** the rule carries three premises in declaration order
- **AND** the `factor` and `discount` premises are `input` premises
- **AND** the `order` premise is a `named` premise with binding name `"order"`

### Requirement: An ambient input SHALL be found by name with the type verified

A named scope input SHALL be resolved by **name**, and the resolved binding's type SHALL be verified
with the relation that decides if a value can be used (see `conversion-goals`), including its nullness. The name SHALL NOT encode the type, and the type SHALL NOT
participate in selecting which binding is resolved.

A name SHALL resolve among the `@Ambient` parameters of the generated method. They SHALL be visible at every place of the method.
A name that resolves to nothing, and a name that resolves to a
binding whose type does not verify, SHALL both refuse the candidate with an engine-worded reason (see
`conversion-goals`).

#### Scenario: A binding is selected by name, not type
- **WHEN** two named inputs of the same type are published under different names
- **THEN** a `named` premise resolves the one matching its binding name

#### Scenario: A type mismatch refuses the candidate
- **WHEN** a `named` premise declares a type to which the resolved binding's type is not assignable
- **THEN** the candidate is refused with a message naming both types

#### Scenario: An ambient value inside a lambda
- **WHEN** a method that maps the elements of a list needs an ambient value of the generated method
- **THEN** the value is supplied inside the lambda

#### Scenario: A matching key with a compatible type binds

- **WHEN** `map(Customer c, @Ambient Person simon)` reaches a method declaring `@Ambient Person simon`
- **THEN** the premise is bound from the `"simon"` binding

#### Scenario: A renamed consumer parameter binds through an explicit key

- **WHEN** `map(Customer c, @Ambient Person simon)` reaches a method declaring `@Ambient("simon") Person p`
- **THEN** the premise is bound from the `"simon"` binding and the generated argument is `simon`

#### Scenario: A same-name type mismatch is a refusal, not a non-match

- **WHEN** `map(Customer c, @Ambient Person simon)` reaches
  `default Address mapAddress(CustomerAddress a, @Ambient Customer simon)`
- **THEN** the candidate is refused with a reason naming the binding name `simon`, the resolved type `Person`,
  and the requested type `Customer`, positioned at the called method
- **AND** the refusal is rendered by the realisation renderer rather than being reported during expansion
- **AND** `mapAddress` is NOT silently treated as inapplicable

#### Scenario: Two same-typed ambients are distinguished by key

- **WHEN** a mapper declares `Diff map(@Ambient Person simon, @Ambient Person alice)`
- **THEN** both bindings are published, under keys `"simon"` and `"alice"` respectively, and neither shadows
  the other

#### Scenario: A nullable ambient value for a non-null parameter
- **WHEN** `map(Customer c, @Ambient @Nullable Person simon)` reaches a method declaring a non-null `@Ambient Person simon`
- **THEN** the candidate is refused with a message that states that the value can be `null`

#### Scenario: A nullable element of an ambient list
- **WHEN** an `@Ambient List<@Nullable String> names` reaches a method declaring `@Ambient List<String> names`
- **THEN** the candidate is refused with a message naming both types

### Requirement: A path and a name SHALL use the one declaration of an @Ambient parameter

A parameter is declared one time. Thus a declared source path and a request by name SHALL each use that one declaration. At each place of a method, both SHALL give the same value.

#### Scenario: Both access paths use the one declaration

- **WHEN** the parameter is reached once by name from inside a lambda and once by a source path outside of it
- **THEN** each uses that declaration

### Requirement: A source path names the parameter and not its key

A source path SHALL use the name of an `@Ambient` parameter. The key SHALL only connect it with the parameters of conversion methods.

#### Scenario: A parameter with a key
- **WHEN** a method has the parameter `@Ambient("tenant") Context ctx`, and a binding declares the source `ctx.id`
- **THEN** the generated code reads the value from `ctx`

### Requirement: A reader alone reads the annotation of a called method

A strategy that calls a method with a named-binding parameter SHALL declare the premise of this parameter as `Premise.named`, with the name that percolate gives for the parameter. The strategy SHALL NOT read the annotation, and SHALL NOT consult the named inputs of the scope. The engine resolves the name.

#### Scenario: MethodCallBridge declares a by-name premise
- **WHEN** `MethodCallBridge` offers a call to a candidate whose parameter is annotated
- **THEN** it emits a `named` premise with the name that the candidate states for this parameter

#### Scenario: An annotation of a third party
- **WHEN** a reader of a third party declares a parameter of the candidate as inherited, and the parameter has no `@Ambient`
- **THEN** `MethodCallBridge` treats it as one with `@Ambient`
