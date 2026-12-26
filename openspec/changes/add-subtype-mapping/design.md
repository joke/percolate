# Design

## Context

- The types of a source and a target decide the structure of a mapping (`mapping-structure`). A goal is `source => target` and has no place. Equal goals have equal answers.
- A declaration of the author comes before the types: declared parts of a target (`DeclaredCase`) and a named method (`NamedCase`). Branches are the third declaration of this kind.
- A rule can have one scoped premise, and thus one body: the content of a lambda (`PlanBuilder.step` takes the first one, `Expr.Step` has one optional body).
- `EnumConversion` is the model for a strategy that reads an annotation, asks the source level and `percolate.switch.style`, and renders statements. Below the return value, statements become a helper method (`MethodBody.helperCall`). This helper gets only the operands of the rule.
- The artifacts stay at Java 11. `TypeElement.getPermittedSubclasses` exists since JDK 17.

Checked with javac 25 on 2026-12-26, outside of this repository:

| Question | Result |
|---|---|
| Can a processor that is compiled with `--release 11` read the permitted subtypes by reflection on the interface `TypeElement`? | yes, for source files and class files |
| Also without a `permits` clause? | yes |
| With `--release 11`, for a Java 17 class file? | the type does not look sealed, the list is empty |
| Type patterns in a `switch` with `--release 17`? | an error of javac; they need `--release 21` |
| `instanceof` with a variable with `--release 17`? | compiles |

The rest of this design is not prototyped. Certainty: high for D1 to D5, medium for D6 and D7.

## Goals / Non-Goals

**Goals:**
- Each branch is an ordinary goal, so nothing new decides how a `DogDto` becomes a `Dog`.
- The engine knows that branches exist, but not what an annotation, a sealed type or a `switch` is.

**Non-Goals:**
- Percolate does not find the subtypes of a sealed type itself.
- Branches for a property (`@Map(target = "pet")`). The author declares a method for the pair, and the property uses it.
- `@Map` lines that all branches share.
- Generic classes as a branch.
- A target that selects the branch.
- A warning for a mapper method that takes a supertype and has no branches.

## Architecture

**There is no shift in the architecture, but the model of a plan grows:** a step can have more bodies than one. The search, the cost and the direction from the target to the source stay as they are. The strategy stays local: it reads the goal and asks `ResolveCtx`.

```mermaid
flowchart TD
  G["goal PetDto => Pet<br/>with branches"] -->|"source can be absent"| P["rule PRESENT<br/>same goal for the present value"]
  P --> G
  G -->|"source is present"| R["rule BRANCH<br/>strategy SubtypeDispatch"]
  R -->|"premise branch DogDto"| D["goal DogDto => Dog"]
  R -->|"premise branch CatDto"| C["goal CatDto => Cat"]
  R -->|"premise otherwise"| O["goal PetDto => Pet<br/>without branches"]
  D --> N["the usual cases"]
  C --> N
  O --> N
```

## Decisions

### D1. The annotation has a source and a target

`@MapSubtype(source = DogDto.class, target = Dog.class)`, repeatable, like `@MapEnum`.

The target could be left out, because the method that takes a `DogDto` shows it. It is mandatory, because then the goal is exact: a missing method gives "no conversion from DogDto to Dog", and a method that only fits by accident is not taken.

The reader gives the names of both classes as text. The strategy asks `ResolveCtx.typeElementNamed` for the types, so `DirectiveInput` does not change.

### D2. A branch is an entry of its own in the sink

`DirectiveSink.branch(DirectiveInput)` stores a branch apart from the options. `Binding` and `Goal` get `branches()`, and `Rule.consumed` states the ones that a rule used. `ValidateOptionConsumptionStage` compares both lists, so an unused branch is an error without new code in a stage. The comparison of two inherited declarations (`SharedSignatures`) must include the branches.

Alternative: an option of the return value, as `@MapEnum` is. Rejected: `Goal.options()` is empty for a goal with a named method, because its options belong to the argument of the method. `@MapSubtype` together with `using` would then have no effect, and this pair is the main form of the "otherwise".

### D3. Structure asks for branches before the types

The order for a goal with branches:

1. The goal still has a source path: read it. The rest of the goal keeps the branches.
2. The source can be absent: only offers of the kind `PRESENT`. The goal of the content keeps the branches (`GoalFactory.content`).
3. Else only offers of the kind `BRANCH`. If there is none, the refusals of the strategy are the error.

This stands in a class of its own, `BranchCase`, beside `NamedCase` and `DeclaredCase`. A goal without a source, for example with two mapped parameters, is refused with "branches need one source".

Step 2 comes also before a named method. A method such as `Pet unknown(@Nullable PetDto pet)` is thus not called for `null`: `null` has no subtype, and the rules for absence apply first.

### D4. Two new kinds of premises

- `Premise.branch(subtype, target)`: the goal has the subtype as its source and the declared type as its target, with the nullness of the target of the rule. It has no binding and only the ambient inputs, as an element has. It **keeps the caller**, because the value is the complete source and not a part of it. The rule against self-calls and the check for cycles then work without a change.
- `Premise.otherwise(type, reason)`: the same goal without its branches. It needs a declaration of the author: a source of the return value, or parts of the target. This is the same rule as for a `MEMBER`, which also needs one (`RuleAdmission.isDeclared`). Without it, the engine refuses the rule with the text `reason`, which the strategy writes.

The strategy cannot see if the "otherwise" is declared, and it does not need to. `Goal` still tells no strategy which parts of a target an author declared.

If no "otherwise" is necessary, the rule has no such premise. A declaration that no rule can use is then an error. `BranchCase` finds it: the binding has parts or a named method, and the selected rule has no premise `otherwise`. A source without `using` is permitted, because it says which value the branches read.

### D5. The strategy `SubtypeDispatch`

It lives in `strategies-builtin` with its reader, and gives one rule or refusals:

1. Resolve and check each branch (the errors of the spec). A wrong branch is refused at its own position.
2. Sort: a subtype before its supertype, else in the order of the declarations. The sort must be stable. It also satisfies the rule of Java 21 that a pattern cannot stand after one that covers it.
3. Compute if the source is covered:

```
covered(T) = a branch has T or a supertype of T as its source
          or (T is abstract or an interface) and T is sealed and each permitted subtype is covered
```

4. If it is not covered, add the premise `otherwise`. Its reason names the missing subtypes of a sealed type, or says that other subtypes can exist, and proposes the declaration.

`ResolveCtx` gets the question `permittedSubtypes(TypeMirror)`. `CompileResolveCtx` answers it by reflection on the interface `TypeElement`, not on the class of the compiler, because that class is not exported. If the method does not exist, the answer is empty.

Alternative: compile the processor for Java 17. Rejected: the artifacts stay at Java 11 (decision of 2026-12-25).

### D6. A step has a list of bodies

`Expr.Step.body` becomes a list. A `Body` gets an optional variable, because the "otherwise" reads the source itself. These places change: `Expr.values` and `steps`, `PlanBuilder.step`, `Locals.countStep`, `MethodBody`, and `ValidateCheckedExceptionsStage`. A body of a branch is not a lambda, so a checked exception that the mapper method declares is permitted there. In a helper method it is not, but a helper stands only in a null-safe mapping, which is a lambda for this check already.

A source with branches counts as a value with more users than one, so that it gets a local variable.

`BranchCodegen` is a new form of `Codegen`. The engine gives it the source, the source level, and for each body the type, the variable, the local variables and the value, apart from each other. The code of the strategy decides between `return`, `yield` and a single expression.

Alternative: the bodies as complete statements with `return`. Rejected: a `switch` expression needs `yield`, and a `switch` statement over types is longer to read.

| Source level | Form for one branch |
|---|---|
| 11 to 15 | `if (pet instanceof DogDto) { final DogDto dogDto = (DogDto) pet; return this.dog(dogDto); }` |
| 16 to 20 | `if (pet instanceof DogDto dogDto) { return this.dog(dogDto); }` |
| from 21 | `case DogDto dogDto -> this.dog(dogDto);` in `return switch (pet) { ... };` |

The variable exists in each form, so the bodies are the same. The local variable of the first form follows `percolate.locals.final` and `percolate.locals.var`, so the engine renders its declaration.

After the last `instanceof` stands the "otherwise". For a covered sealed type it is `throw new IllegalStateException(...)`, as in the classic `switch` of an enum. javac needs a last statement, and it is reached only if a subtype is added and the mapper is not compiled again. In the `switch`, Java throws its own exception.

`percolate.switch.style` is read by two strategies then. The parsing moves out of `EnumConversion` into a shared class of the module.

### D7. A helper method gets the values of the mapper method that it uses

`helperCall` gives the helper only the operands of the rule. The bodies of branches also read parameters of the mapper method: `@Ambient` values, and the source for the "otherwise". The helper gets one more parameter for each parameter that a body reads and that no body declares. Other values cannot occur, because each body makes its own reads (`PlanBuilder.Scope.reads`).

### D8. The plan and the errors

- `Spot` needs no new place: a branch stands at the place of its rule, and its types are declared.
- `UnreachedGoals.closest` follows only the first goal without a plan. For branches, each one without a plan must be reported.
- The cost of the rule is the sum of all bodies. It decides nothing, because the case has only one rule.

## Risks / Trade-offs

- [The author changes a hierarchy that is not sealed and forgets a branch] → The value goes to the "otherwise" that the author declared. The manual recommends sealed types.
- [javac knows that a subtype of a generic sealed type cannot occur, percolate asks for it] → The author adds a branch or an "otherwise". A `switch` with it still compiles.
- [A permitted subtype is not visible for the package of the mapper] → It can have no branch. The author declares a branch for a visible supertype of it, or an "otherwise".
- [A branch that can never apply, because all permitted subtypes of its abstract source have own branches] → It is not reported. The code is correct.
- [Branches together with `@Map` for parts work only with exactly one mapped parameter, because a source of the return value and parts of it contradict each other] → The error says that the branches need one source. The author can move the parts into a method and name it with `using`.
- [A class that a different annotation processor generates is no type yet] → The error is transient, and a later round tries again, as for a missing name.
- [The new constants break a strategy of a third party that has a `switch` over `Rule.Kind` or `Premise.Kind`] → 2.0.0 is a breaking release.

## Migration Plan

No mapper must change. An implementor of `DirectiveSink` adds `branch(DirectiveInput)`. To go back, remove the annotation: it has an effect only where it is written.

## Corrections during the implementation

- A helper method for branches is never `static`, independent of `percolate.helpers.static`, because a branch calls methods of the mapper through `this` (`MemberPlan.instanceHelper`).
- `ResolveCtx.permittedSubtypes` and `ResolveCtx.isNameable` are default methods, so an implementor of the seam must add neither.
- The engine work is split into `BodyGoals`, `BranchStatements` and `ExpressionTypes`, because the method shape rules of PMD did not accept it in the existing classes.
- `UnreachedGoals.starts` gives each body of a branch that has no plan, and the reasons are reported for each one (D8). The message about an undeclared source does not apply to branches.
- The strategy of branches gives no rule for a source that is `@Nullable` or a presence: absence is decided before the branches.
- Only the bodies of `Premise.each` and `Premise.present` are lambdas. A branch can thus call a method with a checked exception, if the mapper method declares it and the branches are not in a helper method.
- The signature comparison of inherited declarations takes the branches in the order of their declaration.
- Without a strategy for branches the compilation fails, but the message does not mention the branches. This can occur only if a reader ships without its strategy.

## Corrections after the verification

- A `defaultValue` or a `constant` for the return value is an error on a method with branches. The default is a member of the return value and the constant has no source path, so such a goal has no source. Before, the error asked for a `@Map(source = ...)` that the author had written. `BranchCase` now says what is wrong. A support for them can follow later without a break.
- `@MapSubtype` on a `default` method or a concrete method has no effect and no error, as each other annotation of percolate on such a method. This is older than the change, and it stays.
