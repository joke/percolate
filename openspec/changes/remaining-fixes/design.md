# Design

## Context

The review lists these defects with the numbers B14 to B46. The artifacts of all modules and the generated code support Java 11 (decision of 2026-12-25): the artifacts have one Java version, and it is the oldest version for which percolate generates code.

## Goals / Non-Goals

**Goals:**
- One test for each defect, before its correction.

**Non-Goals:**
- `ZonedDateTime` with the zone of the author, and `OffsetDateTime` without the zone of the server. This is a change of rules for dates and needs its own decision.
- The class of a new container (`List.of` or `ArrayList`, the order of a converted `Set`).
- Records or sealed types in generated code. Nothing that percolate generates needs them now. If a later feature needs them, it uses the source version of the compilation, as `switch.style` does.

## Decisions

### D1. A complete body below the root becomes a helper method

An enum conversion with a classic `switch` is a list of statements and cannot stand in an expression. The code generation puts such a body into a private helper method of the generated class and calls it. The setter assembly already works in this way. Equal bodies share one helper.

Alternative: always generate a switch expression. Rejected: it needs Java 14.

### D2. SQL types

`java.sql.Date` and `java.sql.Time` throw for `toInstant()`. `java.sql.Date` converts with `toLocalDate()`, and `java.sql.Time` with `toLocalTime()`. `java.sql.Timestamp` stays an instant. The code names these types only if the source has them, because the module `java.sql` can be missing.

### D3. The name of a nested mapper

`Outer.Inner` generates `Outer_InnerImpl`. A `$` is legal but looks like a class of the compiler. A mapper that is not nested keeps its name.

### D4. The JDK

`EnumConversion` calls `SourceVersion.valueOf("RELEASE_14")` in a static field, which fails on JDK 11 to 13. A comparison of the number of the version has no such limit. No JDK 11 was available in the review, so the first task proves the defect.

### D5. Options

A strategy declares the names of its options, and the processor gives them to the compiler as supported. Each option with a fixed list of values checks its value with one shared component. The error names the option, the value and the permitted values.

### D6. Arrays as elements

The code uses a type argument (`Stream.<String[]>of(array)`, `List.<String[]>of(array)`) if an element is an array. This prevents that Java reads the array as a list of arguments.

### D7. A default for a presence target (defect A1)

A declared default was obeyed for a `null` source only, because `Optional` and `Mono` are not `null` if they are empty. Every declaration is obeyed or is an error: the default is now the content of the target if the source is absent. `NullnessCrossing` asks the presence type of the target for a container that has the default if it is empty, through `Presence.withDefault(container, value)`: `Optional` uses `or`, `Mono` uses `defaultIfEmpty` (no blocking), and each other presence type with `valueOrNull` gets a default implementation that wraps the value or the default. A presence type without any of these refuses the default with a reason. A `null` source becomes a container with the default first, so the source expression runs once. The processor knows neither `Optional` nor `Mono` by name.

A `Mono` that takes the value of a presence type of a third party reads it through an `Optional` (defect A3): `Mono.justOrEmpty` unwraps an `Optional` argument, so an `Optional` content lost its wrapper.

### D8. The static type of a copy (defect A2)

A copy is made with the diamond (`new ArrayList<>(list)`). As the result of a lambda, Java has no target type for it, and a `Stream<ArrayList<A>>` does not collect into a `List<List<A>>`. The generated code casts such a result to the declared type. No cast is necessary where the step only maps a value to a copy of itself (`Optional.ofNullable(list).map(copy).orElse(null)`); if that whole expression is the result of a lambda, the cast stands around it. Where an array is made from the stream, the cast is not necessary but is there: one rule for all lambdas.

### D9. A method with a checked exception (defect A4)

The generated method already copies the `throws` clause of the mapper method, so a call directly in its body compiles if the exception is declared there. A call in a lambda never compiles. A validation stage (`ValidateCheckedExceptionsStage`) walks the plan and refuses the other calls, so it concerns only the method that would be used; the search does not change, and no other method takes the place of the refused one. A strategy whose code makes a value in a lambda of its own says so with `Premise.deferred()`; the default text of `NullnessCrossing` is the only such case in the built-in strategies.

Alternative: refuse each method with a checked exception. Rejected: it breaks mappers that compile today.

### D10. An unusable method is named (defect A5)

The member query keeps the methods that the generated class cannot call. `RealisationDiagnosticsStage` appends the first one that takes the source of the closest miss and gives its target, to the text for a missing conversion. It does not affect the search.

- 7.6 (A6): a small change of the build, so it is done: two `annotationProcessor` entries, reactor-core as a peer dependency, and one reactive mapper with its spec.

- 6.2: the full check found PMD and CodeNarc violations of the code and the specs of this change; they are corrected without a suppression. `StrategyGuard` keeps what a strategy threw in a `CompletableFuture` that runs on the same thread: PMD forbids a `catch` of `RuntimeException`, and a guard around code of a third party must see each exception.

## Risks / Trade-offs

- [The name of a generated class changes for a nested mapper] → The migration page names it. Frameworks with injection do not need the name.
- [The change has many independent parts] → Each group of tasks can be committed alone.

## Corrections while implementing

- **1.2 (to D6).** Three forms were wrong. `Flux.just(array)` took an array as its elements, so it has a type argument now. An array of a generic type was made raw (`new Optional[] {..}`), which Java does not compile, so it is made with wildcards and cast: `(Optional<String>[]) new Optional<?>[] {v}`. No Java code creates a generic array without an unchecked cast, so a method of the generated class with such a value has `@SuppressWarnings("unchecked")`.
- **1.3 (to D1).** The names of the helpers do not take the name of a method of the mapper (also an inherited one). This also protects the helpers of the setter assembly. A mapper bean needs no new option: the helper follows `percolate.helpers.*`.
- **2.1.** Both declarations were generated, and both were conversion candidates. One component (`SharedSignatures`) groups the declarations of one signature and takes the one that satisfies all: its result fits each declared result by type and nullness, and it takes each value that a declaration takes. Discovery asks it for the abstract and for the callable methods, so both keep the same declaration (a different one would hide a call of the method itself). If no declaration satisfies all, this is an error at the mapper. Percolate does not build a new signature from parts.
- **2.3.** As planned (D3). This is a change of the name of a generated class, so the commit is marked as breaking.
- **3.1.** A source path reads an `@Ambient` parameter by its parameter name. The keys of a method must still be unique and must not be the name of another parameter (`Duplicate ambient keys SHALL be rejected` stays).
- **3.2.** A check in the processor cannot know the values: `format` and `zone` are words of the built-in annotation, and the engine does not interpret them. A zone that `java.time.ZoneId` does not know is wrong for each mapping, so the directive reader rejects it. A pattern depends on the formatter of the types, so `TemporalFormat` and `LegacyTemporalFormat` each check their formatter and refuse with its message; a pattern that no strategy reads is already the error "has no effect". `LegacyTemporalFormat` no longer formats a `java.time` source by way of a `Date`: that route made the two legacy types ambiguous and hid the reason.
- **3.3 to 3.5 (to D5).** A strategy declares a `CompilerOption` (name and permitted values), not only a name, so one component (`OptionCheck`) checks the options of the engine and of strategies in the same way. It runs once, when the processor starts. The processor still lists `percolate.time.zone` and `percolate.switch.style` itself, because the main spec requires it. `percolate.component.model` keeps its error at the mapper.
- **4.1.** One component (`StrategyGuard`) stands around the three places that run code of a strategy for one method: name resolution, the search, and the rendering of the body. It reads the class of the strategy from the stack trace, so it also names a strategy that threw in code that it gave to the engine, and the engine needs no wrapper around each call. Limit: code in a class of its own, with no frame of the strategy, is not attributed; the exception then goes on as before. After a failure in the search, the further methods of the mapper are not searched.
- **4.2 (to D4).** The run on a real JDK 11 (Temurin 11.0.33, `javac` and `java`, with mappers for enums, dates, a builder, containers and Reactor, also blocking) showed two defects, not one. The second one is bigger: the shaded JavaPoet was made from the classes of upstream JavaPoet, which is compiled for Java 17 (class file version 61), so no release of the processor could load on JDK 11 to 16, and it used `Modifier.SEALED`, which JDK 11 does not have. The build of `lib:javapoet` now changes the version number of its classes and this one name (the builder of `TypeSpec` then asks for `NATIVE`). The classes use no other API or instruction that is newer than Java 11. The build fails if the name is not there exactly once. The build of `lib:javapoet` accepts only the JavaPoet version that was checked, so a new version fails there until somebody does the check that the build file describes. No check of the build finds a use of a newer API itself. Alternatives that were not taken: Square's JavaPoet 1.13.0 (compiled for Java 8, but unmaintained, and its API differs, which changes the SPI), and a vendored, backported copy of the sources. Each artifact and each dependency of the processor path now has class file version 55 or lower.

## Corrections after the verification

- **Varargs.** The override of a varargs method had an array parameter. javac warns for this, so `-Werror` builds failed. The method is now generated with varargs.
- **One method from two super-types (to 2.1).** Three cases were still wrong. A declaration that throws a checked exception could be taken although another declaration does not allow it (invalid code). A raw result was taken as fitting a parameterised one. Percolate reads the annotations of one declaration only, so the name of the declaring interface decided which `@Map` or `@Ambient` had an effect. Now the chosen declaration throws no more than each other one, and its result is a subtype. Declarations with different annotations of percolate (and, if there is one, different parameter names) are an error. Limit: annotations that only a third-party directive reader knows are not compared.
- **Copies (to D8).** A step to an `Optional` or a `Mono` of a copy does not give the type of its operand back, so the copy in its lambda needs its cast (`List<@Nullable List<X>>` to `List<Optional<List<X>>>` was invalid code). With `percolate.locals.var`, the value of a local variable is cast to the declared type, as `var` takes its type from the value (a `defaultValue` for a copied list was invalid code). Both were also defects before this change.
- **A format for a `Timestamp` (to D2).** The formatter for the legacy types had a step from a `Date` and a step from a `Timestamp`. A `Timestamp` is a `Date`, so both applied, and each `format` of a `Timestamp` was an ambiguity (1.3.2 compiled it). Only the step from a `Date` stays.
- **Class names (to D3).** `Outer_Inner` and `Outer.Inner` give one class name. The `Filer` refuses the second class, and the error now says how the name is made.
- **Strategy failures (to 4.1).** A `FutureTask` captures the failure instead of a `CompletableFuture`: the latter wraps a failure and passes a `CompletionException` of a strategy through unwrapped, so its cause was reported, and one without a cause crashed the processor. An `Error` or a checked exception of a strategy is reported like a runtime exception. A `VirtualMachineError` goes on, apart from a `StackOverflowError`, which is a recursion without an end.


| Spec | Change | Class |
| --- | --- | --- |
| `AbsoluteTemporalConversionSpec` | No step from a `Timestamp` to the `Instant`: it is a `Date`, and the step of `Date` reads it | same meaning |
| `LocalTemporalConversionSpec` | The new SQL steps are asked for | same meaning |
| `ArrayContainerSpec` | An array of a generic type is made with wildcards and cast | announced (defect 1.2) |
| `CopiedSourceSpec`, array of a generic type | The code has the cast, and now compiles without a warning | announced (defect 1.2) |
| `FluxContainerSpec` | `wrap` asks if the element is an array | same meaning |
| `MethodBodySpec`, statements below the root | A helper method is called instead of a failure | announced (defect 1.3) |
| `MemberPlanSpec` | The factory reserves the method names of the mapper, so it has `Elements` | same meaning |
| `PlaceMatrixSpec`, `Kind` to `Other` as a property | The column of the present outcomes is removed: the crash is gone | announced (defect 1.3) |
| `MapperRunnerSpec`, internal failure | The enum property does not crash now, so an existing implementation class makes the failure | same meaning |
| `CallableMethodFilterSpec` | One method is one candidate by name and parameter types; the declaration is chosen by `SharedSignatures` | announced (defect 2.1) |
| `DiscoverAbstractMethodsStageSpec` | The stage takes one declaration of each method | same meaning |
| `MapperTypeDecisionsSpec` | The name is made from the mapper type, not from its simple name | announced (defect 2.3) |
| `MethodInputsSpec`, source path of an ambient input | The path uses the parameter name, not the key | announced (defect 3.1) |
| `PercolateProcessorSpec`, first call of `steps` | The options are checked once; `init` asks for the steps too | announced (tasks 3.3 to 3.5) |
| `SetterOptionDocExampleSpec`, unknown helper visibility | It was silently `private`, now it is an error | announced (BREAKING, task 3.3) |
| `ResolveNamesStageSpec`, `ExpandStageSpec`, `BuildMethodBodiesSpec` | The constructors take a `StrategyGuard` | same meaning |
| `NullnessCrossingSpec`, rules with a default | The strategy asks whether the target is a presence type | same meaning |
| `MonoContainerSpec`, another presence type | The value goes through `Optional.ofNullable` | announced (defect A3) |
| `CopiedSourceSpec`, array of a generic type | The copy in the lambda has a cast | announced (defect A2) |
| `MethodBodySpec`, `lambdaBody` | It gets the operand of the lambda | same meaning |
| `MapperRunnerSpec`, invalid code | The row used a checked exception, which percolate refuses now; a compiler with a broken source gives the outcome | same meaning |
| `RealisationDiagnosticsStageSpec`, `DiscoverCallableMethodsStageSpec` | One more interaction for the unusable methods | same meaning |
| `ProcessorModuleSpec`, stages | One more stage, for checked exceptions | announced (defect A4) |
| Specs that this change added or extended | Form only, for CodeNarc and PMD: mocks in place of stubs with a closure, `\|` in place of `\|\|` in data tables, `0 * _` where it was missing, order of the helpers | same meaning |
