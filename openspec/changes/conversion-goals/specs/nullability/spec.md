# Spec Delta

## REMOVED Requirements

### Requirement: Nullness is part of Value identity
**Reason**: There are no values with an identity.
**Migration**: The types of a goal include their nullness, see `conversion-goals`.

## MODIFIED Requirements

### Requirement: A nullable mapper method returns null for null

If the source of the return value of a generated method (see `conversion-goals`) is `NULLABLE` and the return value is `NULLABLE`, the method SHALL return `null` for a `null` source. This SHALL apply also if no binding reads the parameter. If the return value has no source, this rule SHALL NOT apply.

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

The resolver SHALL NOT be threaded through the goal model. A goal key SHALL NOT accept a nullness-resolving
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
- **WHEN** the goal keys, bindings and input types are inspected
- **THEN** none declares a `NullabilityResolver` field or accepts a nullness-resolving function

#### Scenario: A strategy still resolves a discovered element's nullness
- **WHEN** a strategy asks the type-query seam for the type of a candidate method's parameter
- **THEN** the resolver answers, because that element is not a scope input and cannot be pre-resolved

### Requirement: Only a declared default makes a nullable value non-null

The only bridge from `NULLABLE` to `NON_NULL` SHALL be a rule `[coalesce <literal>]` of the plan, and it SHALL exist only when the binding declares a `defaultValue` (see `default-values`).

#### Scenario: Crossing with a default
- **WHEN** a `NULLABLE` source value feeds a `NON_NULL` premise and the binding declares a default
- **THEN** the plan contains a `[coalesce]` rule between the two values

#### Scenario: No crossing without a default
- **WHEN** a `NULLABLE` source value feeds a `NON_NULL` premise and no default is declared
- **THEN** no rule connects the two values, and the processor reports the contradiction
