# Spec Delta

## ADDED Requirements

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
4. The nearest mark: method, class, enclosing class, package, module.
5. `percolate.nullness.default` (see `processor-options`), also for `@NullUnmarked`.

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

`Nullability` SHALL answer if a value fits a demand. Only `NULLABLE` for `NON_NULL` SHALL NOT fit. The relation is thus transitive. The engine SHALL ask this question when it connects a source and when it lands a result, and SHALL contain no other rule about nullness.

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

## MODIFIED Requirements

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

## REMOVED Requirements

### Requirement: Nullability enum in percolate-spi

**Reason**: The enum has two constants, and `join` has no caller.

**Migration**: See "Nullability has two states". A strategy that returns `UNKNOWN` returns the nullness of `nullnessOf` instead.

### Requirement: JspecifyNullabilityResolver resolution algorithm

**Reason**: The algorithm has new rules, and no answer is unspecified.

**Migration**: See "The first rule with an answer decides the nullness of a position" and "Contradictory annotations have no effect".

### Requirement: One relation decides if a nullness fits

**Reason**: `UNKNOWN` is removed, so a scenario of this requirement is not valid any more.

**Migration**: See "Only a nullable value for a non-null demand does not fit".

### Requirement: The only crossing to a non-null value is a declared default

**Reason**: `UNKNOWN` is removed, so a scenario of this requirement is not valid any more.

**Migration**: See "Only a declared default makes a nullable value non-null".
