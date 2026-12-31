# Design

## Context

See `proposal.md` for the reasons. The current state that this design depends on, at commit `625e17c0`:

- `ResolveCtx` has 43 methods. Most of them take a `TypeMirror`, and each default method asks `types()` or `elements()`.
- The questions with a `TypeMirror` are in about 200 lines of production code: 137 in `strategies-builtin`, 15 in the two reactor modules and 47 in `processor`. About 1000 lines of the specs contain one, 690 of them in `strategies-builtin`.
- There are two methods with the name `isAssignable`. The one with `TypeUse` compares the nullness, the one with `TypeMirror` does not.
- The engine calls `ctx.types().isSubtype` in `Specificity`, `Overloads`, `MethodFit` and `NamedCase`. The questions of the seam cannot replace it. `fits` accepts no `int` for a `long`, and `isAssignable` accepts a raw `List` for a `List<A>`, which is no subtype.

A throw-away spike on 2026-12-30 tested if both forms can exist together:

| Check | Result |
|---|---|
| 20 questions with a `TypeUse` beside the old ones, 18 of them as overloads | all modules and all specs compile, also method references such as `ctx::isEnum` |
| Unit tests of `spi`, `strategies-builtin`, `processor`, `reactor`, `reactor-blocking` | 291, 941, 2038, 40 and 30 tests, none failed |
| `InstantLocalDateTimeBridge` and its spec with the new questions | 10 of 10 pass after the correction of the spec. The two methods with a check for `null` become one |

The spike showed two effects on the specs. A stub must have the nullness of the `TypeUse` that the strategy gives, so a spec with a `NULLABLE` target fails with a `NON_NULL` stub. And a second lookup is not made after an empty first one.

Not tested: compile tests, the mutation tests, `withArguments`, `permittedSubtypes`, and the implementation without `types()` and `elements()`.

## Goals / Non-Goals

**Goals:**

- An author describes a type in one way, and never takes it apart to ask a question.
- The compiler finds a wrong use: a question about the nullness and one without it cannot be confused.
- Each commit passes its tests, so the change can be done and reviewed for one module after the other.

**Non-Goals:**

- `ResolvedMethod`, `MemberRequest` and `CodeContext` stay as they are. They hold a declaration of the compiler or the text of code.
- No model of the type system of our own. `TypeKind` and `TypeElement` of the JDK stay in the answers.
- No change of the packages. `organize-spi-packages` does it.
- No second look at the logic of a strategy. Only its questions change.

## Decisions

### D1: `TypeUse` is the one description of a type

> **Warning: this is a shift in the architecture.** The seam was made with the `TypeMirror` as its currency, and `TypeUse` came later. Now the currency is `TypeUse`, and the `TypeMirror` is only its content.

| Today | Then |
|---|---|
| `isType`, `isAssignableToNamed`, `isSameType`, `kind`, `isPrimitive`, `isArray`, `isDeclared`, `isEnum`, `isReferenceType`, `simpleName`, `qualifiedName`, `asTypeElement`, `isNameable`, `textForm` with a `TypeMirror` | the same names with a `TypeUse` |
| `isContainer(TypeMirror, Container)` | `isContainer(TypeUse, Container)` |
| `isAssignable(TypeMirror, TypeMirror)` | `isAssignableType(TypeUse, TypeUse)` (D2) |
| `erasure`, `boxed`, `unboxed`, `primitiveType` give a `TypeMirror` | they give a `TypeUse` |
| `permittedSubtypes(TypeMirror)` gives a `List<TypeMirror>` | takes a `TypeUse` and gives a `List<TypeUse>` |
| `typeElementNamed(name)`, `null` if unknown | `typeNamed(name, arguments...)`, an `Optional<TypeUse>` (D3) |
| `declaredType(element, mirrors...)` | `typeNamed(name, arguments...)`, or `withArguments(type, arguments...)` (D3) |
| `asSuper(TypeUse, TypeElement)` | `asSuper(TypeUse, String name)` |
| `types()`, `elements()` | removed (D4) |
| `typeArgument`, `arrayType`, `isSet`, `isStream` | removed, no caller |
| `isList`, `isOptional`, `isCollection` | `isType(type, "java.util.List")`, `isAssignableToNamed(type, "java.util.Collection")` |

- 34 of the 43 methods stay, some with a new name. `typeUse(type, declaration)` is the only one that takes a `TypeMirror`: it is the way from a declaration of the compiler to a `TypeUse`.
- An answer that is a new type is `NON_NULL`. The erasure keeps the nullness and has no parts.
- The other types of the SPI follow, because an author would convert there otherwise: `TextForm`, `CallableMethods.producing`, `ConversionStep.from` and `Member.getTypeVariables`.
- `ConversionStep.from` makes its type `NON_NULL`, as today.

*Alternative: the questions become methods of `TypeUse`.* `target.isList(ctx)` reads well, but a mocked `ResolveCtx` then no longer decides the answers in a spec, and `TypeUse` gets a second task. Rejected.

*Alternative: keep both forms.* It is no break, but an author still has two languages. Rejected, as the proposal says.

### D2: The comparison without nullness is `isAssignableType`

If `isAssignable` kept its name, the removal of `.getType()` at a call would compile and select the comparison **with** nullness. About ten places in the strategies and as many in the engine need the one without it, for example the subtype of a branch, or a method whose result is `null`-able.

So the first step only renames the old method. After that, no removal of `.getType()` can change the meaning of a call. The name follows `isSameType`: a question with `Type` at its end compares only types.

*Alternative: use `isAssignable` with the nullness everywhere.* It would change the behaviour, and a wrong nullness would get the error for a wrong type. Rejected.

### D3: A type by its name, and a type with other arguments

`typeNamed(name, arguments...)` finds the class and applies the arguments in one step, so the arguments of the `TypeMirror` and those of the `TypeUse` cannot be different. Today `SideLocatedBuilder` and `NullnessCrossing` state them two times.

- Without arguments it gives the raw type, as `Types.getDeclaredType` does. For a class without type parameters this is the class itself. Only `asSuper` and an erasure use the name of a generic class today, so no caller needs `Map<K, V>` with its variables.
- A wrong number of arguments is a defect of the strategy, and the exception of the compiler goes to the guard for extensions.
- `withArguments(type, arguments...)` gives the same class with other arguments. `Wildcards` and `BuilderAssembly` need it, and they already have the type. It keeps the nullness.

*Alternative: `typeNamed(qualifiedName(type), arguments)` in place of `withArguments`.* It needs a lookup that cannot be empty, and so a check that no test can reach. Rejected.

### D4: The engine compares subtypes in `Specificity`

`Specificity` moves to `processor.internal.stages.expand`, a type-boundary package, gets `Types` by injection, and answers `isSubtype(TypeUse, TypeUse)`. The other three callers already have a `Specificity`, because all four need the question for the same reason: to find the most specific method, as Java does. `ExpandStage` gets it by injection and no longer creates it.

*Alternative: `isSubtype` in the seam.* No author needs it, and it is easy to confuse with `fits`. Rejected.

*Alternative: `isSubtype` in `RevealingResolveCtx`.* The four classes and each of their callers would need this type in place of `ResolveCtx`. Rejected.

### D5: Three smaller interfaces

```mermaid
classDiagram
    class TypeQuestions {
        <<interface>>
        typeUse, typeNamed, withArguments
        isType, isSameType, isAssignableType
        fits, isAssignable, asSuper
        kind, erasure, boxed, ...
    }
    class MemberQuestions {
        <<interface>>
        members
        everyMember
    }
    class ExtensionQuestions {
        <<interface>>
        containers, containerOf, viewOf
        isContainer, textForm
    }
    class ResolveCtx {
        <<interface>>
        callableMethods
        option
    }
    class RevealingResolveCtx {
        <<engine>>
    }
    class CompileResolveCtx {
        <<engine>>
        Types, Elements
    }
    TypeQuestions <|-- ExtensionQuestions
    MemberQuestions <|-- ResolveCtx
    ExtensionQuestions <|-- ResolveCtx
    ResolveCtx <|-- RevealingResolveCtx
    RevealingResolveCtx <|.. CompileResolveCtx
```

- `ExtensionQuestions` extends `TypeQuestions`, because `containerOf` and `viewOf` ask about types.
- The proposal of 2026-12-29 also named an interface for methods. `CallableMethods` is this interface already, so `ResolveCtx` keeps the one method that gives it.
- A question that other questions can answer stays a default method: `isType`, `isAssignableToNamed`, `isEnum`, `isReferenceType`, `simpleName`, `qualifiedName`, `containerOf`, `viewOf`, `isContainer`. `kind` and the questions about it read the content of the `TypeUse`.
- `CompileResolveCtx` implements the others: `isSameType`, `isAssignableType`, `erasure`, `boxed`, `unboxed`, `primitiveType`, `typeNamed`, `withArguments` and `asSuper` are new there.
- The benefit is order for the reader and a smaller parameter for a helper. No behaviour depends on it.

*Alternative: one interface with headings in comments.* It is less code, but a helper cannot say what it needs. Rejected, as the proposal says.

### D6: `callableMethods()` is never `null`

Only a `ResolveCtx` that is made before `DiscoverCallableMethodsStage` could give `null`. `ResolveNamesStage` makes it, and it runs later. `ResolveCtxFactory` requires the value, and the checks in `MethodCallBridge`, `Overloads`, `SourceCheck` and `PropertyTypes` are removed.

### Decisions of the implementation

- The new questions are abstract from the start, except those that other questions answer. So tasks 2.1 and 2.2 are one step, and `FakeResolveCtx` and the other test implementation of `ResolveCtx` implement them in that step.
- The answers about types are in `CompilerTypes` in the expansion package, because `CompileResolveCtx` became a God class for PMD.
- `ResolveCtx` names only `MemberQuestions` and `ExtensionQuestions` in its `extends` clause, because PMD refuses `TypeQuestions`, which `ExtensionQuestions` extends already.
- `CompileResolveCtx.typeNamed` and `withArguments` wrap the exception of the compiler, because its text names neither the type nor the arguments.
- `withArguments` gives the compiler the enclosing type if that one has type arguments, so it also works for a class inside of a generic class.
- `CreationCheck.wildcard` asks `ctx.kind` for a wildcard argument. It is an engine class outside of the type-boundary packages, so it does not examine the type of the compiler itself.
- Code that only makes a text from a type calls `toString` on it, for example the signatures of two constructors in `ConstructorCall` and the key of a helper method in `ObjectAssembly`. It is the exception of the requirement for code that only makes a text, and it keeps each error text as it was.
- `TypeUse.text()` names a class inside of a generic class as `Outer<A>.package.Outer.Inner<B>`. It did so before this change, and the change does not correct it.

- Task 7.1 names a compile test of a generic builder from Lombok, but the specs have none. The generic builder of `MemberMatrixSpec`, which is written by hand in the shape of Lombok, verifies the port. A real `@lombok.Builder` on a generic class of the same compilation finds no conversion, also at the start commit of this change. So it is no effect of this change.

- `ResolveCtx` declares no default method any more. So the specs of its default methods are gone, and with them the `FakeResolveCtx` of `spi`, which no other spec used. Task 11.1 thus removes the fake and does not only edit it. `ExtensionQuestionsSpec` keeps the features of `containerOf`, `viewOf` and `isContainer`.

## Risks / Trade-offs

- [A call silently selects the comparison with nullness] → The rename in the first step (D2). The specs state which question is asked, and the compile tests with `@Nullable` elements stay as they are.
- [A stub does not match, because its nullness is different] → The specs are strict and fail at once. They do not pass by mistake.
- [A `TypeUse` from `TypeUse.nonNull(type)` has no parts, although its type has some] → A bound of a type parameter (`MapCreation`) is read with `typeUse`, because the check for a plain bound reads the parts. The other places use a `TypeUse` that they already have.
- [`typeNamed` gives the raw type, and `element.asType()` gave the type with its variables] → The callers of today use classes without type parameters, or only the erasure. `@MapSubtype` refuses a generic class, and this check stays. A nested class of a generic class is not tested, so a task covers it.
- [Two forms exist for a time] → The old ones are only in `ResolveCtx`, and the new ones in the smaller interfaces. The last step removes them in one place, and the compiler finds each caller that is left.
- [`CompileResolveCtx` becomes larger, and PMD can call it a God class] → Then the answers about types go into a class of their own beside `Supertypes` and `NullnessRelation`. No suppression.
- [A third-party extension does not compile] → 2.0.0 already breaks each extension, so this is the time for it. The migration page shows each question.

## Migration Plan

Each step is one or more commits, and all tests of the affected modules pass after each commit.

```mermaid
flowchart LR
    A[1 prepare: rename, Specificity, no null] --> B[2 new questions beside the old ones]
    B --> C[3-8 strategies-builtin, one package after the other]
    C --> D[9 reactor modules]
    D --> E[10 engine]
    E --> F[11 remove the old questions, rule and manual]
```

- Overloads make it possible: `isType(TypeMirror, String)` and `isType(TypeUse, String)` exist together. `primitiveType(TypeKind)` cannot have two results, so it changes in one step with its two callers. `TextForm` and `CallableMethods.producing` are implemented by others, so each one changes in one step with its package.
- No commit keeps a deprecated question for users. The old forms are never released.
- A return is possible after each step with `git revert`, because the new questions do not change the old ones.
