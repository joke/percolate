# Spec Delta

## ADDED Requirements

### Requirement: One relation decides if a nullness fits

`Nullability` SHALL answer if a value fits a demand. Only `NULLABLE` for `NON_NULL` SHALL NOT fit. The engine SHALL ask this question when it connects a source and when it lands a result, and SHALL contain no other rule about nullness. The relation SHALL NOT be a free edge of the graph, because it is not transitive.

#### Scenario: The nine combinations
- **WHEN** each nullness is compared with each demanded nullness
- **THEN** only `NULLABLE` for `NON_NULL` does not fit

#### Scenario: Unknown does not connect nullable to non-null
- **WHEN** a `NULLABLE` value fits an `UNKNOWN` value of the same type, and a `NON_NULL` target of that type exists
- **THEN** no route leads from the `NULLABLE` value to the target

### Requirement: The only crossing to a non-null value is a declared default

The only bridge from `NULLABLE` to `NON_NULL` SHALL be a unary plan Operation `[coalesce <literal>]`, and it SHALL exist only when the binding declares a `defaultValue` (see `default-values`). All combinations that contain `UNKNOWN` SHALL pass through without an Operation.

#### Scenario: Crossing with a default
- **WHEN** a `NULLABLE` source Value feeds a `NON_NULL` port and the binding declares a default
- **THEN** the plan contains a `[coalesce]` Operation between the two Values

#### Scenario: No crossing without a default
- **WHEN** a `NULLABLE` source Value feeds a `NON_NULL` port and no default is declared
- **THEN** no Operation connects the two Values, and the processor reports the contradiction

#### Scenario: UNKNOWN passes through
- **WHEN** a producer's nullness is `UNKNOWN` and the port demands `NON_NULL`
- **THEN** no crossing Operation is emitted and the value passes through unchanged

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

The error for a `NULLABLE` value in a `NON_NULL` position SHALL name the target and SHALL state that the source can be `null`. For a nullable result it SHALL name the method. It SHALL NOT name the type of an intermediate value. It SHALL name three solutions: a `defaultValue`, a `@Nullable` target, and a method that accepts `null`. The generic "no plan" message SHALL NOT replace it. The error SHALL also be reported for a target with no declared nullness, if the method has no plan.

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

## MODIFIED Requirements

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

## REMOVED Requirements

### Requirement: The NULLABLE to NON_NULL crossing is an explicit Operation
**Reason**: Percolate no longer generates `requireNonNull`.
**Migration**: See "The only crossing to a non-null value is a declared default". Declare a `defaultValue`, a `@Nullable` target, or a method that accepts `null`.
