# Nullability Spec

## Purpose

Defines the SPI-level `Nullability` enum with its two states, and the processor-internal `NullabilityResolver` / `NullabilityAnnotations` machinery that derives them for the types of mapper code. Establishes the package boundary (the resolver is processor-internal, a strategy reads a type with `ResolveCtx.typeUse`), the order of the rules for one position (primitive → declaration → type argument → nearest mark → `percolate.nullness.default`), and the error for annotations that the compiler hides.

## Requirements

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

### Requirement: NullabilityAnnotations configuration

The processor SHALL define an immutable configuration class `io.github.joke.percolate.processor.nullability.NullabilityAnnotations` (Lombok `@Getter`, a `final` class with `final` fields and an explicit constructor that defensively copies its inputs) holding four FQN sets:

- `Set<String> nullableFqns` — annotation FQNs treated as `@Nullable`.
- `Set<String> nonNullFqns` — annotation FQNs treated as `@NonNull`.
- `Set<String> markedFqns` — annotation FQNs treated as `@NullMarked`.
- `Set<String> unmarkedFqns` — annotation FQNs treated as `@NullUnmarked`.

The processor SHALL ship a default instance pre-seeded with the JSpecify FQNs:
- `nullableFqns` ⊇ `{ "org.jspecify.annotations.Nullable" }`
- `nonNullFqns` ⊇ `{ "org.jspecify.annotations.NonNull" }`
- `markedFqns`  ⊇ `{ "org.jspecify.annotations.NullMarked" }`
- `unmarkedFqns` ⊇ `{ "org.jspecify.annotations.NullUnmarked" }`

`NullabilityAnnotations` SHALL be provided to `JspecifyNullabilityResolver` via Dagger. The provider SHALL merge the JSpecify defaults with any FQNs read from the options for additional "nullable" and "non-null" annotations (see the `processor-options` capability). No option SHALL add an annotation that marks a class, a package or a module.

`NullabilityAnnotations` SHALL be immutable — the FQN sets are wrapped via `Set.copyOf(...)` (or equivalent) before storage so external mutation of input collections has no effect.

#### Scenario: Default NullabilityAnnotations includes JSpecify FQNs
- **WHEN** the default `NullabilityAnnotations` instance is inspected
- **THEN** `nullableFqns` contains `"org.jspecify.annotations.Nullable"`
- **AND** `nonNullFqns` contains `"org.jspecify.annotations.NonNull"`
- **AND** `markedFqns`   contains `"org.jspecify.annotations.NullMarked"`
- **AND** `unmarkedFqns` contains `"org.jspecify.annotations.NullUnmarked"`

#### Scenario: Custom annotation FQNs from ProcessorOptions are merged
- **WHEN** `ProcessorOptions.nullness.customNullableAnnotations` contains `"com.example.Nullable"`
- **THEN** the resolver-bound `NullabilityAnnotations` includes both `"com.example.Nullable"` and the JSpecify default in `nullableFqns`
- **AND** an additional "non-null" annotation is in `nonNullFqns` in the same way

#### Scenario: NullabilityAnnotations is immutable
- **WHEN** a `NullabilityAnnotations` is constructed from a mutable input set
- **AND** the caller subsequently mutates that input set
- **THEN** the configuration's stored set is unchanged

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

### Requirement: Percolate generates no null check that throws

Generated code SHALL NOT contain a check that percolate adds and that throws for a `null` or an empty value. If a `NULLABLE` value or an `Optional` feeds a `NON_NULL` position and no `defaultValue` applies, the processor SHALL report a compile error. A conversion that can fail for a different reason, for example the parsing of a text, SHALL stay available.

#### Scenario: A nullable source feeds a non-null slot
- **WHEN** a `@Nullable String` source feeds a non-null `String` slot and the binding has no default
- **THEN** the compilation fails

#### Scenario: A nullable value is unboxed
- **WHEN** a `@Nullable Integer` source feeds an `int` slot and the binding has no default
- **THEN** the compilation fails

#### Scenario: A method that accepts null resolves the contradiction
- **WHEN** the mapper has `default String required(@Nullable String s)` and a `@Nullable String` source feeds a non-null slot
- **THEN** the generated code calls `required` and the compilation succeeds

#### Scenario: Code without null marking
- **WHEN** neither the source nor the target has a declared nullness
- **THEN** the value passes through unchanged

### Requirement: Null passes through a conversion to a nullable target

If the source of a conversion is `NULLABLE` or an `Optional`, and the demanded result is `NULLABLE`, an absent source SHALL give a `null` result, and the conversion SHALL NOT be called. This SHALL apply to conversion methods, built-in conversions and container mappings. A method that accepts `null` itself SHALL be called directly.

#### Scenario: A conversion method with a non-null parameter
- **WHEN** a `@Nullable UUID` source feeds a `@Nullable String` slot through `String conv(UUID id)`
- **THEN** a `null` source gives `null`, and `conv` is not called

#### Scenario: A nullable list
- **WHEN** a `@Nullable List<UUID>` source feeds a `@Nullable List<String>` slot
- **THEN** a `null` source gives `null`

#### Scenario: A nullable source feeds an Optional
- **WHEN** a `@Nullable UUID` source feeds an `Optional<String>` slot through a conversion
- **THEN** a `null` source gives an empty `Optional`

#### Scenario: An Optional source with a conversion
- **WHEN** an `Optional<UUID>` source feeds a `@Nullable String` slot through `String conv(UUID id)`
- **THEN** the generated code is `opt.map(…).orElse(null)`, and `conv` is not called for an empty value

#### Scenario: A conversion with a nullable result
- **WHEN** a `@Nullable UUID` source feeds a `@Nullable String` slot through `@Nullable String conv(UUID id)`
- **THEN** the compilation succeeds, and a `null` source gives `null`

#### Scenario: The options of the binding still apply
- **WHEN** a binding with a `format` maps a `@Nullable LocalDate` to a `@Nullable String`
- **THEN** a date that is not `null` is rendered with that format

#### Scenario: A method that accepts null wins
- **WHEN** both `String conv(UUID id)` and `@Nullable String convNullable(@Nullable UUID id)` can feed the slot
- **THEN** the generated code calls `convNullable` directly

### Requirement: A nullable mapper method returns null for null

If the source of the return value of a generated method (see `graph-expansion`) is `NULLABLE` and the return value is `NULLABLE`, the method SHALL return `null` for a `null` source. This SHALL apply also if no binding reads the parameter. If the return value has no source, this rule SHALL NOT apply.

#### Scenario: An assembled bean
- **WHEN** a mapper declares `@Nullable V v(@Nullable U u)` with a binding from `u.a`
- **THEN** the generated method returns `null` for `null` and reads no property of `u`

#### Scenario: A bean with only a constant
- **WHEN** a mapper declares `@Nullable V v(@Nullable U u)` and its only binding is a `constant`
- **THEN** the generated method returns `null` for `null`

#### Scenario: Two mapped parameters
- **WHEN** a mapper declares `@Nullable V v(@Nullable U u, @Nullable W w)` with a binding from `u.a`
- **THEN** the generated method returns an object, and `u.a` follows the rule for a nullable path

#### Scenario: A nullable list method
- **WHEN** a mapper declares `@Nullable List<String> list(@Nullable List<UUID> ids)`
- **THEN** the generated method returns `null` for `null`

#### Scenario: An ambient parameter does not count
- **WHEN** the method has one nullable mapped parameter and one `@Ambient` parameter
- **THEN** the rule applies to the mapped parameter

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

### Requirement: Nullness SHALL be resolved by exactly one rule

Exactly one component SHALL decide a construct's nullness. No other component SHALL infer nullness by matching an
annotation's name, simple or qualified. In particular, debug and rendering code SHALL consult the resolver's
answer through the graph rather than re-deriving it.

#### Scenario: The debug renderer does not re-derive nullness
- **WHEN** the DOT renderer displays a type's nullness mark
- **THEN** it reads the nullness recorded on the graph, and matches no annotation name

#### Scenario: No second nullness rule exists
- **WHEN** the processor's sources are searched for annotation-name matching against a nullness annotation
- **THEN** only the single resolver implementation matches, and it does so through its configured annotation set

#### Scenario: Scoping rules are honoured everywhere
- **WHEN** a type in a `@NullMarked` scope carries no explicit annotation
- **THEN** every component reporting its nullness agrees with the resolver, including debug output

### Requirement: A method position is nullable by its declaration or by its type argument

The nullness of a return or parameter position of a mapper method or a conversion method SHALL come from the annotation of the declaration. If the declaration has none, the annotation of the type argument SHALL decide. If neither has one, the scope of the declaration SHALL decide, as for a method without type variables.

#### Scenario: The declaration is nullable
- **WHEN** a base type declares `@Nullable T map(S source)` and the mapper supplies `CustomerView` for `T`
- **THEN** the return position is nullable

#### Scenario: The type argument is nullable
- **WHEN** a base type declares `T map(S source)` and the mapper supplies `@Nullable CustomerView` for `T`
- **THEN** the return position is nullable

#### Scenario: Neither is annotated
- **WHEN** neither the declared type nor the type argument is annotated and the base type is in a null-marked scope
- **THEN** the return position is non-null

#### Scenario: The declaration is non-null
- **WHEN** a base type declares `@NonNull T map(S source)` and the mapper supplies `@Nullable CustomerView` for `T`
- **THEN** the return position is non-null

### Requirement: The crossing applies to produced values

The crossing from `NULLABLE` to `NON_NULL` SHALL apply to the result of an operation in the same way as to a source value. A non-null slot, a non-null mapper return value and a primitive slot without a default SHALL each be a compile error.

#### Scenario: A nullable conversion result feeds a non-null slot
- **WHEN** a conversion method returns `@Nullable B` and feeds a non-null slot, and no default is declared
- **THEN** the compilation fails and the error names the slot

#### Scenario: A nullable conversion result is the mapper return value
- **WHEN** a conversion method returns `@Nullable B` and produces a non-null mapper return value
- **THEN** the compilation fails

#### Scenario: A nullable conversion result feeds a nullable slot
- **WHEN** a conversion method returns `@Nullable B` and feeds a `@Nullable` slot
- **THEN** the generated code contains no guard

#### Scenario: A used mapper returns a nullable result
- **WHEN** a method of a used mapper returns `@Nullable B` and feeds a non-null slot
- **THEN** the compilation fails

#### Scenario: A non-null method wins
- **WHEN** a method with a non-null result and a method with a `@Nullable` result can both feed a non-null slot without a default
- **THEN** the generated code calls the method with the non-null result, in each declaration order

### Requirement: Nullability has two states

The `percolate-spi` module SHALL define an enum `io.github.joke.percolate.spi.Nullability` with exactly two values, in this declaration order:

- `NULLABLE` — the value may be null.
- `NON_NULL` — the value is never null.

No value SHALL stand for an unspecified nullness. `Nullability` SHALL reside in the package `io.github.joke.percolate.spi` (covered by the existing `@NullMarked` package declaration).

#### Scenario: Nullability has exactly two values in declaration order
- **WHEN** `Nullability.values()` is invoked
- **THEN** the result contains exactly `NULLABLE`, `NON_NULL` in that order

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

### Requirement: Contradictory annotations have no effect

If one place of a rule has an annotation for "nullable" and one for "non-null", or both `@NullMarked` and `@NullUnmarked`, the rule SHALL have no answer at this place, and the next place or rule SHALL decide.

#### Scenario: Contradictory annotations are ignored
- **WHEN** one position has `@Nullable` and `@NonNull`, and its class is `@NullMarked`
- **THEN** the result is `NON_NULL`, because the mark decides

#### Scenario: Contradictory marks are ignored
- **WHEN** a class has `@NullMarked` and `@NullUnmarked`, and its package is `@NullMarked`
- **THEN** a type without an annotation is `NON_NULL`

### Requirement: Only a nullable value for a non-null demand does not fit

`Nullability` SHALL answer if the outermost nullness of a value fits a demand. Only `NULLABLE` for `NON_NULL` SHALL NOT fit. The relation is thus transitive. The engine SHALL ask this question when it connects a source and when it lands a result, and SHALL contain no other rule about nullness than this one and the rule for type arguments.

#### Scenario: The four combinations
- **WHEN** each nullness is compared with each demanded nullness
- **THEN** only `NULLABLE` for `NON_NULL` does not fit

### Requirement: Only a declared default makes a nullable value non-null

The only bridge from `NULLABLE` to `NON_NULL` SHALL be a unary plan Operation `[coalesce <literal>]`, and it SHALL exist only when the binding declares a `defaultValue` (see `default-values`).

#### Scenario: Crossing with a default
- **WHEN** a `NULLABLE` source Value feeds a `NON_NULL` port and the binding declares a default
- **THEN** the plan contains a `[coalesce]` Operation between the two Values

#### Scenario: No crossing without a default
- **WHEN** a `NULLABLE` source Value feeds a `NON_NULL` port and no default is declared
- **THEN** no Operation connects the two Values, and the processor reports the contradiction

### Requirement: An annotation on a member describes its value

An annotation for "nullable" or "non-null" on a method, a field or a parameter SHALL have the same effect as the same annotation on the type of that element. It SHALL NOT describe the elements of a container or of an array.

#### Scenario: An older annotation on a getter
- **WHEN** a getter has an additional "nullable" annotation that is permitted only on methods, and it feeds a non-null target without a default
- **THEN** the compilation fails, as with the JSpecify `@Nullable`

#### Scenario: An older annotation on a parameter and on a field
- **WHEN** a constructor parameter or a field of the target has such an annotation
- **THEN** a nullable source can feed it

#### Scenario: A container
- **WHEN** a getter with such an annotation returns a `List<String>`
- **THEN** the list is nullable, and its elements are not

### Requirement: An author decides the meaning of unspecified nullness

A position without an annotation and without `@NullMarked` SHALL be treated as the option `percolate.nullness.default` says. A `@NullUnmarked` scope and a scope without a mark SHALL be equal. This SHALL apply to sources, targets, parameters and results.

#### Scenario: No annotations with the default value
- **WHEN** neither the mapper nor its types have an annotation, and the option is not set
- **THEN** the generated code contains no handling of `null`

#### Scenario: A nullable source for an unmarked target
- **WHEN** a `@Nullable` source feeds a target without a mark, no default is declared, and the option is not set
- **THEN** the compilation fails, and the error names the target and the three solutions

#### Scenario: Defensive code
- **WHEN** the option is `nullable`, and a mapper without annotations converts a list
- **THEN** the generated method returns `null` for a `null` list

#### Scenario: Defensive code and a null-marked target
- **WHEN** the option is `nullable`, and a source without a mark feeds a target in a `@NullMarked` class
- **THEN** the compilation fails

### Requirement: Hidden annotations are an error

If the compiler hides the type annotations of class files, and a mapper reads the nullness of a compiled class whose class file names an annotation for "nullable" that is permitted on types, the processor SHALL report an error for this class. The option `percolate.nullness.unreadable` with the value `ignore` SHALL prevent the error, and a hidden annotation SHALL then be treated as absent.

#### Scenario: A library class with a hidden annotation
- **WHEN** a mapper reads a class of a library that has a `@Nullable` getter, and the compiler hides type annotations
- **THEN** the compilation fails

#### Scenario: A class without such an annotation
- **WHEN** a mapper reads a compiled `@NullMarked` class that contains no annotation for "nullable"
- **THEN** no error is reported

#### Scenario: A class without a mark
- **WHEN** a compiled class without a mark has a field of the type `List<@Nullable String>`, and the compiler hides type annotations
- **THEN** the compilation fails

#### Scenario: The compiler shows the annotations
- **WHEN** the compiler shows the type annotations of class files
- **THEN** no error is reported, and `@Nullable` has the same effect as in source code

#### Scenario: A class that is compiled in the same build
- **WHEN** a mapper reads a class that comes from source
- **THEN** no error is reported, also if an old class file of it exists

#### Scenario: An unchanged class of the same module
- **WHEN** an incremental build reads an unchanged class with `@Nullable` from its class file, and the compiler hides type annotations
- **THEN** the compilation fails

#### Scenario: A class in a named module
- **WHEN** the class with the hidden annotation is on the module path
- **THEN** the compilation fails

#### Scenario: An annotation that is only permitted on methods
- **WHEN** a compiled class uses only an additional annotation that is not permitted on types
- **THEN** no error is reported, and the annotation has its effect

#### Scenario: The author accepts the risk
- **WHEN** the option is `ignore`
- **THEN** no error is reported, and the hidden annotation has no effect

### Requirement: The error for hidden annotations names its solutions

The error for hidden annotations SHALL name the class, the compiler argument that shows the annotations, and the option that accepts the risk. If the version of the compiler cannot support the argument, the error SHALL name a sufficient version of the JDK instead of the argument.

#### Scenario: A compiler that can support the argument
- **WHEN** the error is reported by a compiler of version 17 or later
- **THEN** it names `-XDaddTypeAnnotationsToSymbol=true`, and states that an update of the JDK is necessary if the argument is already set

#### Scenario: An older compiler
- **WHEN** the error is reported by a compiler below version 17
- **THEN** it names a recent JDK, and does not name the argument

#### Scenario: Two classes
- **WHEN** a mapper reads two classes with hidden annotations
- **THEN** one error is reported for each class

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
