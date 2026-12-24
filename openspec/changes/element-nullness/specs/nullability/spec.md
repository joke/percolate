# Spec Delta

## ADDED Requirements

### Requirement: Each part of a type has a nullness

The nullness of a type SHALL include the nullness of each type argument, each array component and each bound of a wildcard, at each depth. The order of the rules for one position SHALL apply to each part.

#### Scenario: An annotated element in null-marked code
- **WHEN** the type `Map<String, List<@Nullable String>>` is read in a `@NullMarked` class
- **THEN** only the element of the inner list is nullable

#### Scenario: An annotation and a mark mean the same
- **WHEN** one class declares `List<@NonNull String>` without a mark, and a `@NullMarked` class declares `List<String>`
- **THEN** both types are equal

### Requirement: A type is read where it is declared

The nullness of each part of a type SHALL come from the place that declares the type: the class of the source, the class of the target, or the method. The mark of the mapper SHALL NOT decide about a type of a different class.

#### Scenario: A null-marked target and a mapper without a mark
- **WHEN** a `@NullMarked` target class has a constructor parameter `List<Integer>`, the mapper has no mark, and `percolate.nullness.default` is `nullable`
- **THEN** a `null` element for this parameter is a compile error

#### Scenario: A target without a mark and a null-marked mapper
- **WHEN** a target class without a mark has a constructor parameter `List<Integer>`, the mapper is `@NullMarked`, and `percolate.nullness.default` is `nullable`
- **THEN** the parameter accepts `null` elements

### Requirement: Type arguments fit only with the same nullness

A value SHALL fit a demand only if the nullness of each type argument is equal, at each depth and for each generic type. The rule SHALL also apply to an array component. For a wildcard, the argument SHALL fit the bound.

#### Scenario: A nullable element for a non-null element
- **WHEN** a `List<@Nullable String>` feeds a `List<String>` in null-marked code
- **THEN** the compilation fails

#### Scenario: A nullable argument of a type that is no container
- **WHEN** a `Map<String, @Nullable Address>` feeds a `Map<String, Address>` in null-marked code
- **THEN** the compilation fails

#### Scenario: A nested argument
- **WHEN** a `List<List<@Nullable String>>` feeds a `List<List<String>>` in null-marked code
- **THEN** the compilation fails

#### Scenario: A wildcard
- **WHEN** a `List<String>` feeds a `List<? extends @Nullable String>` in null-marked code
- **THEN** the compilation succeeds, and the target gets a copy of the list

#### Scenario: An array
- **WHEN** a `@Nullable String[]` feeds a `String[]` in null-marked code
- **THEN** the compilation fails

#### Scenario: A method of the author solves the difference
- **WHEN** the mapper has `default Map<String, Address> present(Map<String, @Nullable Address> m)` and the types of the second scenario
- **THEN** the generated code calls `present`

### Requirement: The error for a type argument names both types

If a source and a target differ only in the nullness of a type argument, and no other route exists, the error SHALL name the target, both types and the solution to write a method.

#### Scenario: A map
- **WHEN** a `Map<String, @Nullable Address>` feeds the target `addresses` of the type `Map<String, Address>`
- **THEN** the error names `addresses` and both types, and proposes a method

### Requirement: The content of some types is never null

A strategy module SHALL be able to declare a type whose type arguments are never `null`. The type arguments SHALL then be `NON_NULL` if no annotation says something different. Percolate SHALL declare this for `Optional`, `Mono` and `Flux`.

#### Scenario: Code without null marking
- **WHEN** a mapper without a mark declares `Optional<String>`, and `percolate.nullness.default` is `nullable`
- **THEN** the `Optional` is nullable, and its content is not

#### Scenario: An explicit annotation
- **WHEN** a mapper declares `Flux<@Nullable String>`
- **THEN** the elements are nullable

## MODIFIED Requirements

### Requirement: NullabilityResolver is processor-internal

The processor SHALL define an interface `io.github.joke.percolate.processor.nullability.NullabilityResolver` with the following shape:

```java
public interface NullabilityResolver {
    TypeUse resolve(TypeMirror type, Element scope);

    Optional<Nullability> annotatedNullness(TypeMirror type);
}
```

`annotatedNullness` gives the answer of an annotation of the type itself, or nothing. The description of a type as its supertype needs it, because an annotation of a type variable wins over the type argument.

`NullabilityResolver` SHALL NOT reside in `percolate-spi`. Strategy authors SHALL NOT call the resolver — instead, strategies hand the type and the element that declares it to the type-query seam, which invokes the resolver opaquely. This boundary is structural: `percolate-spi` declares no compile dependency on the processor module.

The resolver SHALL NOT be threaded through the graph model. `Scope` SHALL NOT accept a nullness-resolving
callback: a scope's own input declarations carry their nullness already resolved, resolved once where they are
declared. The resolver SHALL remain reachable only through the type-query seam, for the elements a strategy
discovers mid-expansion (a candidate's parameters and return, a constructor's parameters, an accessor's member),
which are not scope inputs and cannot be pre-resolved.

The processor module SHALL provide exactly one `NullabilityResolver` binding via Dagger as `@Singleton NullabilityResolver`. The binding SHALL be `JspecifyNullabilityResolver`.

#### Scenario: NullabilityResolver resides in processor.nullability package
- **WHEN** the location of `NullabilityResolver.java` is inspected
- **THEN** the file resides under `processor/src/main/java/io/github/joke/percolate/processor/nullability/`
- **AND** does not reside under `spi/src/main/java/`

#### Scenario: Strategy SPI does not import NullabilityResolver
- **WHEN** the source of any class under `spi/src/main/java/io/github/joke/percolate/spi/` or `strategies-builtin/src/main/java/` is inspected
- **THEN** no source line imports `io.github.joke.percolate.processor.nullability.NullabilityResolver`

#### Scenario: Dagger binds exactly one NullabilityResolver
- **WHEN** the processor module's bindings are inspected
- **THEN** exactly one `@Provides`-or-`@Binds` method returns `NullabilityResolver`
- **AND** the bound implementation is `JspecifyNullabilityResolver`

#### Scenario: The graph model holds no resolver
- **WHEN** `Scope`, its implementations, and the source-binding collaborators are inspected
- **THEN** none declares a `NullabilityResolver` field or accepts a nullness-resolving function

#### Scenario: A strategy still resolves a discovered element's nullness
- **WHEN** a strategy asks the type-query seam for the type of a candidate method's parameter
- **THEN** the resolver answers, because that element is not a scope input and cannot be pre-resolved

### Requirement: Nullness is part of Value identity

A `Value`'s nullness, including the nullness of each type argument, SHALL be part of its identity key (`scope`, `location`, `type`, `nullness`):
every Value has exactly one definite nullness, set with its type, never resolved per chosen
producer. `NullabilityResolver` is consulted where a type is declared; code generation never consults it.

#### Scenario: Divergent nullness yields distinct Values
- **WHEN** one producer yields `street:String` NULLABLE and a port demands `street:String` NON_NULL
- **THEN** two distinct Values exist, connected only through an explicit crossing Operation

#### Scenario: Different nullness of an element
- **WHEN** one constructor declares `xs` as `List<String>` and a second one declares it as `List<@Nullable String>`
- **THEN** two distinct Values exist

#### Scenario: Different text with the same meaning
- **WHEN** one type has an annotation for "non-null" and an equal type has only the mark of its class
- **THEN** both use the same Value

### Requirement: The first rule with an answer decides the nullness of a position

The first of these rules with an answer SHALL decide:

1. A primitive type and `void` are `NON_NULL`.
2. An annotation of the declaration: on its written type, or on the method, field or parameter itself.
3. An annotation of the type argument that replaces a type variable.
4. For a type argument: the declaration that the content of its type is never `null`.
5. The nearest mark: method, class, enclosing class, package, module.
6. `percolate.nullness.default` (see `processor-options`), also for `@NullUnmarked`.

#### Scenario: Direct @Nullable on a type-use position returns NULLABLE
- **WHEN** `resolve(typeMirrorAnnotatedWithJSpecifyNullable, anyScope)` is invoked
- **THEN** the result is `NULLABLE`
- **AND** no mark is read

#### Scenario: Direct @NonNull returns NON_NULL
- **WHEN** a type with the JSpecify `@NonNull` is resolved in a `@NullUnmarked` class, and the default is `nullable`
- **THEN** the result is `NON_NULL`

#### Scenario: @NullMarked on the enclosing class returns NON_NULL for an un-annotated type
- **WHEN** `resolve(unannotatedTypeMirror, methodElementWhoseEnclosingClassIsNullMarked)` is invoked
- **THEN** the result is `NON_NULL`, for each value of the default

#### Scenario: @NullUnmarked nested inside @NullMarked uses the default
- **WHEN** `resolve(unannotatedTypeMirror, scopeWhoseImmediateEnclosingMethodIsNullUnmarkedAndOuterClassIsNullMarked)` is invoked
- **THEN** the result is `NON_NULL` with the default `nonnull`, and `NULLABLE` with the default `nullable`
- **AND** the `@NullMarked` on the outer class is NOT consulted (closest enclosing scope wins)

#### Scenario: @NullMarked on package-info.java returns NON_NULL when no closer marker exists
- **WHEN** `resolve(unannotatedTypeMirror, scopeInsideAPackageWhosePackageInfoIsNullMarked)` is invoked
- **AND** no enclosing class or method carries `@NullMarked` or `@NullUnmarked`
- **THEN** the result is `NON_NULL`

#### Scenario: @NullMarked on the module
- **WHEN** an un-annotated type is resolved, only its module is `@NullMarked`, and the default is `nullable`
- **THEN** the result is `NON_NULL`

#### Scenario: Type-use on a generic argument is detected
- **WHEN** `resolve(typeArgumentMirrorAnnotatedWithJSpecifyNullable, scope)` is invoked — for example, the `T` of `List<@Nullable String>`
- **THEN** the result is `NULLABLE` (via direct type-use check)

#### Scenario: No annotation and no mark use the default
- **WHEN** `resolve(unannotatedTypeMirror, scopeWithNoEnclosingMarker)` is invoked and neither the package nor the module has a mark
- **THEN** the result is `NON_NULL` with the default `nonnull`, and `NULLABLE` with the default `nullable`

#### Scenario: A primitive type is never nullable
- **WHEN** an `int` is resolved without a mark, and the default is `nullable`
- **THEN** the result is `NON_NULL`

### Requirement: Only a nullable value for a non-null demand does not fit

`Nullability` SHALL answer if the outermost nullness of a value fits a demand. Only `NULLABLE` for `NON_NULL` SHALL NOT fit. The relation is thus transitive. The engine SHALL ask this question when it connects a source and when it lands a result, and SHALL contain no other rule about nullness than this one and the rule for type arguments.

#### Scenario: The four combinations
- **WHEN** each nullness is compared with each demanded nullness
- **THEN** only `NULLABLE` for `NON_NULL` does not fit

### Requirement: A null contradiction names its solutions

The error for a `NULLABLE` value in a `NON_NULL` position SHALL name the target and SHALL state that the source can be `null`. For a nullable result it SHALL name the method. It SHALL NOT name the type of an intermediate value. It SHALL name three solutions: a `defaultValue`, a `@Nullable` target, and a method that accepts `null`. For an element it SHALL name only a `@Nullable` element and a method that accepts `null`, because a default does not apply to an element. The generic "no plan" message SHALL NOT replace it. The error SHALL also be reported for a target with no declared nullness, if the method has no plan.

#### Scenario: The message helps the author
- **WHEN** a nullable source feeds a non-null slot without a default
- **THEN** the error names the slot and the three solutions

#### Scenario: A conversion is between the source and the target
- **WHEN** a `@Nullable UUID` source feeds a non-null `String` slot through `String conv(UUID id)`
- **THEN** the error names the slot and does not call `UUID` the type of the slot

#### Scenario: An unmarked target that cannot be null
- **WHEN** a mapper without null marking declares `int t(@Nullable Integer s)`
- **THEN** the error names the return value and the three solutions

#### Scenario: A method that does not read the source
- **WHEN** a method with a nullable result could produce the target, but it does not read the declared source
- **THEN** the error about its result is reported only if there is no other reason

#### Scenario: An element of a list
- **WHEN** a `List<@Nullable A>` feeds a `List<B>` with non-null elements through `B conv(A a)`
- **THEN** the error names an element of the target, and does not name `defaultValue`
