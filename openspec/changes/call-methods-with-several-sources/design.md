# Design

## Context

See `proposal.md` for the motivation. These facts of the code shape the design:

- `MapDirectiveReader` refuses `using` without a `source`. A constant is the only binding without a source path today, and it cannot have `using`.
- `MethodCallBridge` counts the mapped parameters, because the `processor` module does not read `@Ambient`. It emits one `FROM` premise and one `NAMED` premise for each `@Ambient` parameter.
- The engine resolves a `NAMED` premise by its key during the search (`CallRules.missingInput`). The value is given as it is and is never converted.
- `NamedCase` selects between the methods of a name by the type of the one mapped parameter.

The behaviour of names in class files was measured with javac 25:

| Element | no flag | `-g` | `-parameters` |
|---|---|---|---|
| source of the compilation | known | known | known |
| record component | known | known | known |
| constructor, method with a body | `arg0` | known | known |
| abstract method | `arg0` | `arg0` | known |

The table was repeated with javac 17.0.20, 21.0.13 and 25.0.2, with the same result for each. These are the JDKs that are available on the machine; the processor runs on Java 17 or later.

Gradle and Maven set `-g` by default. So `-parameters` is necessary only for abstract methods of compiled classes, and for classes without debug information. Percolate needs the names, not the argument.

A probe with two `@Ambient` parameters of the type `String` showed a wrong result today. A compiled mapper method `(in, tenant, user)` and a compiled method `(id, user, tenant)` were connected through `arg1` and `arg2`. The code compiled, and `user` got the value of `tenant`.

The processor is `isolating` for Gradle. An incremental build thus reads unchanged classes of the same project from class files. A probe with Gradle 9.6.1 and an isolating processor confirmed this, without `-parameters`: the full build gave `first, second` for an inherited abstract method, and the incremental build after a change of the mapper only gave `arg0, arg1`.

## Goals / Non-Goals

**Goals:**

- The engine knows a mechanism, not `@Map` or `@Ambient`.
- Strategies stay myopic: they do not see the parameters of the mapper method.
- One path for the conversion of a value, also for an argument by name.

**Non-Goals:**

- To select a method with several mapped parameters without `using`.
- To parse class files for the names.

## Decisions

This change adds to the SPI, but it does not change the architecture: a strategy still states what it needs, and the engine supplies it.

### D1: The reader binds the target without a source

`MapDirectiveReader` calls `bind(target, [])` and `using(target, name)`. The core derives "arguments by name" from a bound binding that has a named method, no source path and no argument of a default. `DirectiveSink` gets no new entry point, only a new sentence in its Javadoc.

*Alternative:* bind each argument as a child of the target. Rejected: a child is a property of the target, and the reader does not know the parameters of the named method.

### D2: A new premise asks for a parameter by its name

`Goal.hasNamedArguments()` is new, with the default `false`. For such a goal, `MethodCallBridge` emits `Premise.input(name, type)` of the new kind `INPUT` for each parameter without `@Ambient`, and `NAMED` for the others as before.

```mermaid
flowchart LR
    R[MapDirectiveReader] -->|bind without source, using| B[Binding]
    B --> G[Goal: using, hasNamedArguments]
    G --> M[MethodCallBridge]
    M -->|INPUT account| E{engine: parameter with this name?}
    M -->|INPUT settings| E
    E -->|yes, Java accepts it| V[the parameter as it is]
    E -->|yes, other type| C[own goal: parameter to type]
    E -->|no| X[refusal with a proposal]
```

| Kind | Looks in | Converts | Visible in called methods |
|---|---|---|---|
| `NAMED` | the ambient values, by key | no | yes |
| `INPUT` | all parameters of the mapper method, by parameter name | yes | no |

*Alternative:* use `MEMBER`, as a constructor does. Rejected: a member copies a container, and errors would name `displayName.settings` as a target. A named method must get the list of the source itself.

*Alternative:* permit conversions for `NAMED`. Rejected: it would change `@Ambient`.

### D3: The engine resolves the names in the search

The place is the same as for `NAMED`, because only the strategy knows which parameters are `@Ambient`. `INPUT` uses `MethodInputs.published`, the lookup for the first segment of a source path. So the result is the same as for a written `source`, also for an `@Ambient` parameter with a different key.

- `GoalFactory` keeps all inputs, not only the ambient ones, for a goal with named arguments. It must not use the implicit source for it, also at the return value.
- The goal of an argument has the parameter as its source, no declarations, and the caller of its parent. The existing rules for `null` and for endless calls then apply.
- `PlanBuilder` reads the parameter directly if no goal is necessary.
- `Spot` gets a place for an argument: "the argument 'settings' of the target 'displayName'".

A `null` argument for a non-null parameter is an error, as for a constructor. With one `source`, percolate does not call the method and the target is absent. With several arguments it is not clear which one decides that, so the author must write it in the method.

### D4: Names find the candidates, types select between them

`NamedCase` gets a second branch for goals with named arguments:

```mermaid
flowchart TD
    A[own, inherited and used methods with the name] --> B{each INPUT name exists?}
    B -->|for none| M[using-misfit: which names are missing]
    B -->|yes| S{all candidates take the same names?}
    S -->|no| X[ambiguous-using]
    S -->|yes| P[first phase with a match: subtypes, then boxing]
    P -->|match| T[most specific, compared by name]
    P -->|no match| C[search: exactly one with a conversion]
    T -->|equal types| U[mapper first, then the order of uses]
    T -->|none is most specific| X
```

This is the existing order of `NamedCase.closest`, `mostSpecific` and `preferred`, applied to a map from names to types and not to one type. The case with one `source` becomes a map with one entry, so both forms share one implementation. The most specific type wins before the origin of the method: a `Duck` method of a used type wins over a `Pet` method of the mapper. A probe showed that `using` with a `source` and automatic conversion methods do the same today.

The nullness of an argument does not select. The selected method then causes the error for a null contradiction.

Java has no rule for candidates with different sets of parameters, because a Java call states its arguments. So this is an ambiguity.

*Alternative:* the method with the most parameters wins. Rejected: a new parameter of the mapper method would silently select a different method.

*Alternative:* select an overload by the value at run time. Rejected: `@MapSubtype` is the declared form for this, and it makes the author say what happens with other values. A call by name of a method with branches uses its branches without additional work, because the branches are in the body of that method. A branch itself still calls a method with one mapped parameter; other values reach it with `@Ambient`.

### D5: One component selects between methods

The discovery is already in one place: `CallableMethodIndexer` finds the own, inherited and used methods, `SharedSignatures` merges a method that is inherited twice, and all others ask the index. The selection is not:

| Place | Question | Today |
|---|---|---|
| `NamedCase` | the method for `using` | own copy of "most specific", and the order of `uses` |
| `MethodFit` | the method for an automatic call | own copy of "most specific" |
| `Overloads` | the setter for a value | own copy of "most specific" |
| `PropertyTypes` | the result of the method for `using` | no "most specific", each parameter counts, also an `@Ambient` one |
| `RuleNode` | the order of `uses` | own copy of the position in `NamedCase` |

The last but one is an error, not only a repetition: the search selects `map(Duck)`, and `PropertyTypes` also counts `map(Pet)`. A probe showed that such a mapper is refused.

`Specificity` is a new component of the engine that `expand` and `resolve` share. It gets candidates, each with a map from names to parameter types, and the types of the arguments. It returns the most specific candidates of the first phase with a match. The callers keep their own phases, because these are different on purpose: an automatic call never selects by the present value of an absent source, and `Overloads` compares setters. The position in `uses` moves to one method for `MethodCandidate`.

`PropertyTypes` asks the strategies for the calls of the goal, as the search does, and uses the selection of `NamedCase`. So it knows which parameters are `@Ambient` without reading the annotation. `Shapes` already asks strategies in this stage.

```mermaid
flowchart LR
    N[NamedCase] --> S[Specificity]
    F[MethodFit] --> S
    O[Overloads] --> S
    P[PropertyTypes] --> N
```

*Alternative:* put the selection into the SPI. Rejected: a strategy sees only its own answer, but the selection compares the calls of all strategies. A strategy of a third party offers a call, and the engine selects it by the same rules without any work. A component in the SPI would invite strategies to select on their own.

*Not combined:* `SharedSignatures` decides whether two declarations are one method, and `FirstMethodSelection` finds the opposite of a method by equal types. These are different questions.

### D6: Cycles

`NamedCase.isItself` already compares the caller and the called method, and applies without a change. `ValidateMethodCyclesStage` adds an edge if the goal has a caller. A call by name always gives complete parameters, so each such call is an edge.

### D7: Unread sources

`SourceCheck` runs before the search and must not read `@Ambient`. It treats a parameter of the mapper method as read if a method with the name in `using` has any parameter with this name. This can only be too tolerant, for an overload that is not selected.

### D8: One component decides if a name is known

`ParameterNames` in `processor` answers for an executable element. The names are unknown if both conditions apply:

1. The outermost class is not in `SourceTypes`.
2. The names are exactly `arg0` to `argN` in this order.

*Alternative:* search the class file for `MethodParameters`, as `ClassFileNullness` does for annotations. Rejected: javac already gives the result, and also uses the debug information. The rule is wrong only for a compiled class whose author really wrote `arg0`; a position that is written in `@Map` still works for it.

The users of the component:

| Place | Error in place of |
|---|---|
| `TargetCheck`, for a constructor | "has no property 'first'" and "nothing sets 'arg0'" |
| `SourcePathCheck`, for the first segment | "A source starts with a parameter: arg0" |
| `CallRules`, for `INPUT` | "no parameter with this name" |
| `CallRules`, for `NAMED` if the key is the name of the parameter | a silent connection by position |

For the constructor, the `Property` already has its declaration as a `Subject`. The check asks the component only if a name is missing, so `target = "arg0"` still works. If all parts of a target have the same cause, there is one error for the constructor.

For `NAMED`, also the side that publishes the value counts: an input of a mapper method with unknown names has no known key unless the author wrote one. `Input` therefore says if its key is known.

### D9: An error and no general warning

Percolate cannot see the arguments of javac, and an unknown name often has no effect. A warning for each such class would be wrong for most used types. A hard check of `-parameters` would refuse mappers that work with `-g`. So percolate reports an error only where a mapping needs the name, and the manual recommends the argument for each project.

## Risks / Trade-offs

- [A renamed parameter breaks a mapper] → It is a compile error with a proposal, and never a different value.
- [Two compiled classes that depend on equal `argN` keys no longer compile] → The result was correct only by position. Compile them with `-parameters`, or write the key in `@Ambient("…")`.
- [A `switch` over `Premise.Kind` in a third-party strategy misses `INPUT`] → Strategies create premises and normally do not read them. The migration page names it.
- [A complete object counts as completely read] → This is the existing rule for a method that gets an object.

- [The shared selection changes a result] → The first step only moves code, and the existing specs must pass without an edit. The correction of `PropertyTypes` only accepts mappers that were refused.

## Migration Plan

No step is necessary for sources. The migration page describes the `@Ambient` case. The change is part of 2.0.0, so there is no switch.

## Decisions during the work

Names of compiled classes (tasks 2.1 to 2.5):

- `SourceTypes.declares(element)` answers if the outermost class is a source. `LocationNames` uses it too, so the rule exists once.
- `Input` has the error text of its method if the parameter names are unknown. `isKeyKnown` is false only if the key equals the parameter name, because the processor does not see if the author wrote the key.
- The one error for a constructor comes from two places: `TargetCheck` for a declared name that is no property, and `SupplyCheck` for a mandatory property without a supply. A method without a declaration is not built from parts, so its error does not change.
- The errors are for each mapper method. Two methods that build the same class give two errors.
- `SequenceTexts` is new. It has the texts about sequences of `TargetCheck`, which exceeded the class limit of PMD.

One selection between methods (tasks 3.1 and 3.2):

- `Specificity` has only the rule for the most specific candidates and for equal parameters. Each caller keeps its phases.
- A method is more specific as in Java: each of its parameters is a subtype of that of the other one, or the same, and not all are the same. The delta of `explicit-conversion-method` now says this; its former words would also have ordered methods with unrelated parameter types.
- `Origin` in `processor/model` has the position in `uses`.
- `NamedCalls` in `expand` asks the strategies and selects with `NamedCase` for `PropertyTypes`. If no method takes a source, each result of the name counts, so the search still says why none can be called.

The new form (tasks 4.1 to 6.1):

- `Binding.isByName` is the one place that derives the named arguments. `BranchCase` does not take such a binding for a constant.
- Only a goal with named arguments can use a `Premise.input`, because only such a goal keeps all inputs. For each other goal the rule does not apply, and it is no error. The Javadoc of `Premise.input` says this.
- `GoalFactory.argumentByName` makes the goal of an argument. An `INPUT` thus also works for a rule that is no call of the named method.
- An argument has its own `Spot` with the name of the parameter. It counts as an element there, so that no error proposes a `defaultValue` or `using` for it. The SPI `Place` gets no new method.
- A null contradiction of an argument keeps the text of the strategy. "Make the target @Nullable" means the parameter of the named method there.
- The compile tests are in `NamedArgumentsSpec`, not in `UsingSpec`.
- `Arguments` in `expand` finds the candidates by names with the same check that refuses a call, so the two never disagree. If there is no candidate, each call is offered and the search says why.
- `NamedCalls.resultsByName` gives `PropertyTypes` the results for a call by name, with the same selection.
- `SourceCheck.byName` counts the parameters of each method with the name as read (D7).

The errors for names (tasks 6.2 and 6.3):

- `ArgumentRefusals` in `expand` has the refusals. One refusal of a call names all its parameters without an equal name. It stands at the declaration.
- A similar name is proposed first, else a `source` for a method with one mapped parameter.
- The proposal to remove `source` comes from `GapText.withoutSource` in `validate`, because the strategy does not see the parameters of the mapper method.

Verification:

- The first form of the proposal to remove `source` counted the parameters of the methods. It gave wrong advice for a method that takes a source, for the generated method itself and for overloads with different sets of parameters. `NamedCalls` now asks the strategies: no method takes a source, a method has only names of the mapper method, these methods take one set of names, and none of them is the generated one. The engine thus still reads no annotation.
- With `defaultValue`, `format` or `zone`, the proposal also says to remove the options for the source, because they require a `source`.
- A reason of a strategy says "the target" for what has to take a value. At an argument, `GapText.targetOfArgument` adds that this is the parameter. The SPI `Place` and the texts of the strategies do not change.
- With an overloaded setter and an ambiguity between methods with different result types, the error is that of the setter ("does not select one of them") and not the ambiguity. `using` with a `source` did this before the change too.
