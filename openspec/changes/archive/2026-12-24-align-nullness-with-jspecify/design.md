# Design

## Context

See proposal.md for the motivation. These facts control the design. All of them were tested:

- `Nullability` has three constants. `UNKNOWN` fits in both directions, so the relation "fits" is not transitive.
- `JspecifyNullabilityResolver` reads only the annotations of types. An annotation that is permitted only on a method, a field or a parameter is not a part of the type.
- JDK 17 and 21 do not show type annotations of a class file. With `-XDaddTypeAnnotationsToSymbol=true`, 17.0.20.1 and 21.0.8 show them. JDK 17.0.6 accepts the argument and ignores it. JDK 25.0.2 shows them without the argument.
- A processor cannot see this argument, because it gets only the options that start with `-A`.
- Annotations on a method, a field, a parameter or a class are visible in a class file on each tested JDK. A compiled class can thus show `@NullMarked` and hide `@Nullable`.
- In an incremental Gradle build, an unchanged class of the same module comes from its class file.

A prototype changed only the result of the resolver for unspecified code. With `nonnull` and with `nullable`, all 544 tests of the strategy modules passed. The tests thus cover code without null marking badly, and the tasks add these tests.

The implementation showed that this statement covers only a part of the tests. Four integration tests (`UnmarkedMapperSpec` three, `NullableResultSpec` one) asserted the old behaviour for code without null marking. D2 makes this behaviour an error, so these tests changed. No test of the default value failed, so the stop condition of task 2.4 did not apply.

## Goals / Non-Goals

**Goals:**
- One component reads nullness. After it, there are only two states.
- The result does not depend on the JDK or on the kind of build. If percolate cannot read a class correctly, it says so.

**Non-Goals:**
- A new representation of a type together with its nullness. `element-nullness` adds it.
- A parser for class files.
- Different rules for different packages. An author can put a mark on a package.

## Decisions

### D1: "Unspecified" ends in the resolver

**This is a shift in the architecture.** Today the graph and the strategies know three states. After this change, the resolver knows "unspecified", and all other code knows only nullable and non-null.

```mermaid
flowchart LR
  A["@Nullable"] --> R[resolver]
  B["@NonNull or @NullMarked"] --> R
  C["@NullUnmarked or no mark"] --> R
  O(["percolate.nullness.default"]) --> R
  R --> N["NULLABLE"]
  R --> M["NON_NULL"]
  N --> G["graph and strategies"]
  M --> G
```

"Fits" is then a real order: non-null fits nullable, and the relation is transitive. The rule that only `NULLABLE` for `NON_NULL` does not fit stays the same. `Nullability.join` has no caller in the production code and is removed.

JSpecify makes no difference between `@NullUnmarked` and a missing mark. The option thus applies to both.

**Alternatives:**
- *Keep `UNKNOWN`*: a source without null marking is then used as non-null, and a target as nullable. A `null` can go through without a decision of the author.
- *Only `nonnull`, without an option*: rejected by the user. The author decides if code is written defensively.

### D2: The default value is `nonnull`

The prototype gave these results for code without null marking:

| Case | `nonnull` | `nullable` |
|---|---|---|
| no annotations | the same code as today | the code is in `Optional.ofNullable(…).map(…).orElse(null)` |
| `@Nullable` source | compile error | `null` gets to the target |
| `Optional<T>` for a `T` | compile error | `null` for an empty `Optional` |
| source for a target with `@NullMarked` | no error | compile error |
| `Integer` for an `int` | no error | compile error |

`nonnull` changes no code without annotations, and it reports each annotation that an author wrote and that has no solution.

### D3: The order of the rules for one position

The first rule with an answer decides:

1. A primitive type is non-null.
2. The declaration of the position: the annotations of its written type, and the annotations of the method, field or parameter.
3. The type argument that replaces a type variable at this position.
4. The nearest mark: method, class, enclosing class, package, module.
5. `percolate.nullness.default`.

If one of the rules 2, 3 or 4 finds two contradictory annotations at the same place, it gives no answer. This is the rule of JSpecify.

Rule 2 is before rule 3, because `@NonNull T` is also non-null if the type argument is `@Nullable`.

The annotations of a method, field or parameter apply only to the type of that element. For an element type, the scope of the question is the mapper type, so rule 2 finds none. `@Nullable List<String>` with an older annotation thus describes only the list.

### D4: A probe shows if the compiler hides annotations

The `annotations` module gets one small interface. Its method has a result type with a type annotation of the same module. If the processor does not see this annotation, the compiler hides type annotations. The probe is on the class path of each mapper, because `@Mapper` is in the same module.

The probe gave the correct answer on JDK 17.0.6, 17.0.20.1, 21.0.8 and 25.0.2, each with and without the argument.

**Alternatives:**
- *The version of the JDK*: incorrect for JDK 17 and 21 with the argument.
- *The argument*: not visible for a processor, and incorrect for 17.0.6.

### D5: The class file shows if a class has hidden annotations

The probe alone is not sufficient, because a class without `@Nullable` must not cause an error. If the probe finds nothing, percolate reads the class file and searches the name of each annotation for "nullable". A class file contains the names of its annotations as text, so no parser is necessary.

```mermaid
flowchart TD
  A["the expansion reads the nullness of a class"] --> P{"probe is visible?"}
  P -- yes --> OK["no action"]
  P -- no --> S{"compiled in this build?"}
  S -- yes --> OK
  S -- no --> F{"class file names an annotation for nullable?"}
  F -- no --> OK
  F -- yes --> U{"percolate.nullness.unreadable"}
  U -- ignore --> OK
  U -- error --> E["compile error for the class"]
```

- **Lookup**: `Filer.getResource`. For a class of the unnamed module, the location is `CLASS_PATH`. For a named module, it is `MODULE_PATH` with the name `module/package`. Both were tested. In an incremental Gradle build, the lookup works, and the build stays incremental.
- **An annotation that is not on the class path**: percolate cannot read its targets, so it searches for it. It can be permitted on a type.
- **No class file found**: no error. Percolate reports only what it can prove. This also applies to the classes of the JDK.
- **Which annotations**: only annotations for "nullable" that are permitted on a type. An annotation that is permitted only on a method, a field or a parameter is never hidden. A hidden `@NonNull` never lets a `null` through, so it causes no error.
- **Accuracy**: the error is for a class and not for a member. The search does not show which member has the annotation. The user accepted this.

**Alternative:** *a parser for the class file*. It needs no compiler argument and is exact for each member. Rejected: percolate would then have a second way to read nullness, only for old compilers.

**Verified** with the built jars in a temporary project, with JDK 17.0.20.1 and 21.0.8 (`--release 17`), and with JDK 25.0.2:

| Case | 17.0.20.1 | 21.0.8 | 25.0.2 |
| --- | --- | --- | --- |
| Class path, no compiler argument | error | error | no error |
| Class path, with the argument | `@Nullable` is visible | `@Nullable` is visible | no error |
| Class path, `ignore` | the annotation is absent | the annotation is absent | no error |
| Module path, no compiler argument | error | error | no error |
| Module path, with the argument | `@Nullable` is visible | `@Nullable` is visible | no error |
| Gradle 9.6.1, incremental build, only the mapper changed | error for the unchanged class | error for the unchanged class | not tested |

The build of the last row stayed incremental.

### D6: The round decides which classes come from source

`ExpandStage` runs one time for each mapper. It gives the resolver to the expansion in a wrapper that records the class of each question. The stage puts the names of these classes into the `MapperContext`, and `MapperStep` keeps them as text. The graph and the strategies do not know about it.

The root types of a round are known only in `PercolateProcessor.postRound`, because `BasicAnnotationProcessor.process` is final. `MapperStep` is the only component that knows rounds, so it does the check there:

```mermaid
sequenceDiagram
  participant E as ExpandStage
  participant M as MapperStep
  participant P as PercolateProcessor
  E->>M: names of the classes that were read
  P->>M: postRound with the root types of this round
  M->>M: remove classes from source, check the others
  M->>P: one error for each class and mapper
```

A nested class belongs to its outermost class. A type is from source if it was a root type in this round or in a previous one.

The generated file of the mapper can exist at this time. The error stops the compilation, so the file has no effect.

### D7: The error names the solution for the compiler

> cannot read the `@Nullable` annotations of the compiled class `com.acme.Person`, because this compiler hides them. Add the compiler argument `-XDaddTypeAnnotationsToSymbol=true`. If it is already set, update the JDK. To accept the risk, set `-Apercolate.nullness.unreadable=ignore`

For a compiler below version 17, the second and the third sentence are: "Use a recent version of JDK 17 or later". The position of the error is the mapper type.

### D8: An unknown value of an option is not an error

`percolate.nullness.default` and `percolate.nullness.unreadable` use their default for an unknown value, as each other option with fixed values, except `percolate.component.model`. Upper and lower case are equal. For both options, the default is the strict value, so a spelling mistake never hides a `null`.

**Measured (task 4.6)**: the mappers of the documentation examples (`compileTestJava` of the modules and each `*DocExampleSpec`, 59 mappers) read the nullness of no compiled class. Each class that was read comes from source. Thus no unused class can cause an error there, and the measurement says nothing about mappers that map classes of a library. For these, the risk below stays: a strategy asks about each candidate, also about one that the plan does not use.

## Risks / Trade-offs

- [Mappers without null marking stop compiling] → The error names the three solutions. The migration page has a section for this case.
- [A build on JDK 17 or 21 stops for a class whose `@Nullable` the mapper does not use] → The class has hidden information, and one argument corrects all classes. The option `ignore` exists.
- [An annotation is permitted on types and on methods, for example `@Nullable` of JetBrains. The class file names it, although the annotation of the method is visible] → The annotations of the elements are hidden, so the error is correct for the class.
- [An expansion also asks about classes that are not in the final plan] → This can cause an error for a class that the generated code does not use. Task 4.6 measures it with the documentation mappers.
- [JDK 11 was not available for the tests] → Task 4.5 adds a test with a simulated compiler for the text of the message. The behaviour on JDK 11 stays an assumption.
- [With `nullable`, a `Flux` without null marking does not compile, and `T` to `List<T>` can be ambiguous] → `element-nullness` corrects both. The manual states the limits until then.

## Migration Plan

- The commit footer names the removed constant, the renamed option and each new compile error.
- `percolate.nullness.default=nullable` permits `null` for a target without null marking, as before. It also changes generated code, so it does not restore the old behaviour exactly.
