# Spec Delta

## ADDED Requirements

### Requirement: A path is read segment by segment

The engine SHALL read a source path from its first segment, and SHALL ask all strategies for each segment with the type of the value before it. It SHALL continue from each accessor with a different type or nullness. The first segment SHALL name a parameter of the method.

#### Scenario: Two segments
- **WHEN** a binding reads `p.address.street`
- **THEN** the generated code calls `getAddress()` and then `getStreet()` on its result

#### Scenario: A getter and a field with one type
- **WHEN** a segment `name` has the accessor `getName()` and a public field with the same type and nullness
- **THEN** the generated code calls `getName()`, independent of the order of the strategies

## REMOVED Requirements

### Requirement: Path resolvers emit accessor Operations per segment
**Reason**: A path gives sources for a goal and no operations.
**Migration**: See "A path is read segment by segment".

### Requirement: Input-root base case resolves against the Value's own scope
**Reason**: There are no scopes.
**Migration**: See "A path is read segment by segment".

## MODIFIED Requirements

### Requirement: GetterPathResolver built-in

The `percolate-strategies-builtin` module SHALL ship `io.github.joke.percolate.spi.builtins.GetterPathResolver` implementing `ExpansionStrategy` and annotated `@AutoService(ExpansionStrategy.class)`.

`GetterPathResolver.descend(demand, ctx)` SHALL read the single segment to resolve from `demand.segment()` (see "Path resolvers emit accessor Operations per segment") and, for the type of `demand.parent()`, SHALL:

1. Produce no spec when the parent type's `getKind() != TypeKind.DECLARED` or its element is not a `TypeElement`.
2. Probe for a JavaBean accessor method on the parent type, in this order:
   - `get<Segment>()` where `<Segment>` is the segment with its first character upper-cased (zero parameters, non-Object-class).
   - `is<Segment>()` where `<Segment>` is as above (zero parameters, return type is `boolean` / `java.lang.Boolean`, non-Object-class).
3. If neither matches, produce no spec.
4. On match, emit a single `Read`: label `<methodName>()`, weight `Weights.STEP_GETTER`, result the accessor's return type with the nullness that `ctx.typeUse` reads at the accessor, and codegen rendering `<parent>.<methodName>()`.

`GetterPathResolver` SHALL ignore methods declared on `java.lang.Object`.

#### Scenario: GetterPathResolver matches a JavaBean getter
- **WHEN** `GetterPathResolver` resolves the segment `lastName` against a `Person` candidate that has `String getLastName()`
- **THEN** it emits a single `Read`
- **AND** the spec's output type is `String`
- **AND** the codegen renders `<parent>.getLastName()`
- **AND** the spec's `weight` equals `Weights.STEP_GETTER`
- **AND** its codegen reads from a `Person`

#### Scenario: GetterPathResolver matches an `is` accessor for boolean
- **WHEN** `GetterPathResolver` resolves the segment `active` against a `Person` candidate that has `boolean isActive()`
- **THEN** it emits a single `Read`
- **AND** the codegen renders `<parent>.isActive()`
- **AND** the spec's `weight` equals `Weights.STEP_GETTER`
- **AND** the spec's label is `isActive()`

#### Scenario: GetterPathResolver rejects parameterized overloads
- **WHEN** `GetterPathResolver` resolves the segment `name` against a `Person` candidate that has both `String getName(String suffix)` and no zero-arg `getName()`
- **THEN** it emits no spec

#### Scenario: GetterPathResolver ignores Object methods
- **WHEN** `GetterPathResolver` resolves the segment `class` against an `Object` candidate
- **THEN** it emits no spec even though `Object.getClass()` exists

#### Scenario: GetterPathResolver returns empty for non-declared parents
- **WHEN** `GetterPathResolver` resolves the segment `length` against an `int[]` candidate (array, not declared)
- **THEN** it emits no spec

### Requirement: MethodPathResolver built-in

The `percolate-strategies-builtin` module SHALL ship `io.github.joke.percolate.spi.builtins.MethodPathResolver` implementing `ExpansionStrategy` and annotated `@AutoService(ExpansionStrategy.class)`.

`MethodPathResolver.descend(demand, ctx)` SHALL read the single segment to resolve from `demand.segment()` and, for the type of `demand.parent()`, SHALL:

1. Produce no spec when the parent type's `getKind() != TypeKind.DECLARED` or its element is not a `TypeElement`.
2. Probe for a zero-arg method named exactly the segment on the parent type, ignoring methods declared on `java.lang.Object`.
3. If not matched, produce no spec.
4. On match, emit a single `Read`: label `<segment>()`, weight `Weights.STEP_METHOD`, result the method's return type with the nullness that `ctx.typeUse` reads at the accessor, and codegen rendering `<parent>.<segment>()`.

`MethodPathResolver` SHALL apply uniformly to any `DECLARED` parent type — records, plain classes, interfaces, abstract classes. It SHALL NOT gate on `ElementKind.RECORD`. Records continue to work because their canonical accessors fit the `no-arg method whose simple name equals segment` predicate.

#### Scenario: MethodPathResolver matches a canonical record accessor
- **WHEN** `MethodPathResolver` resolves the segment `x` against a `PointRecord` candidate that is a `record PointRecord(int x, int y)`
- **THEN** it emits a single `Read`
- **AND** the spec's output type is `int`
- **AND** the codegen renders `<parent>.x()`
- **AND** the spec's `weight` equals `Weights.STEP_METHOD`
- **AND** the spec's label is `x()`

#### Scenario: MethodPathResolver matches a fluent-style accessor on a non-record class
- **WHEN** `MethodPathResolver` resolves the segment `street` against an `Address` candidate that is a plain class with `String street() { return street; }`
- **THEN** it emits a single `Read`
- **AND** the spec's output type is `String`
- **AND** the codegen renders `<parent>.street()`

#### Scenario: MethodPathResolver rejects parameterised methods
- **WHEN** `MethodPathResolver` resolves the segment `name` against a `Person` candidate that has only `String name(String suffix)` and no zero-arg overload
- **THEN** it emits no spec

#### Scenario: MethodPathResolver ignores Object methods
- **WHEN** `MethodPathResolver` resolves the segment `toString` against an `Object` candidate
- **THEN** it emits no spec even though `Object.toString()` exists

#### Scenario: MethodPathResolver returns empty for non-declared parents
- **WHEN** `MethodPathResolver` resolves the segment `length` against an `int[]` candidate (array, not declared)
- **THEN** it emits no spec

### Requirement: FieldPathResolver built-in

The `percolate-strategies-builtin` module SHALL ship `io.github.joke.percolate.spi.builtins.FieldPathResolver` implementing `ExpansionStrategy` and annotated `@AutoService(ExpansionStrategy.class)`.

`FieldPathResolver.descend(demand, ctx)` SHALL read the single segment to resolve from `demand.segment()` and, for the type of `demand.parent()`, SHALL:

1. Produce no spec when the parent type's `getKind() != TypeKind.DECLARED` or its element is not a `TypeElement`.
2. Probe for a `VariableElement` on the parent type whose `simpleName` equals the segment, whose `ElementKind` is `FIELD`, and whose modifiers contain neither `PRIVATE` nor `STATIC`.
3. If not matched, produce no spec.
4. On match, emit a single `Read`: label `.<segment>` (a leading-dot field-read label, e.g. `.value`), weight `Weights.STEP_FIELD`, result the field's type (`field.asType()`) with the nullness that `ctx.typeUse` reads at the accessor, and codegen rendering `<parent>.<segment>` (a field read with no parentheses).

#### Scenario: FieldPathResolver matches a public field
- **WHEN** `FieldPathResolver` resolves the segment `value` against a `Box` candidate that has `public String value`
- **THEN** it emits a single `Read`
- **AND** the codegen renders `<parent>.value`
- **AND** the spec's `weight` equals `Weights.STEP_FIELD`
- **AND** its codegen reads from a `Box`

#### Scenario: FieldPathResolver rejects private fields
- **WHEN** `FieldPathResolver` resolves the segment `lastName` against a `Person` candidate that has `private String lastName` (Lombok `@Value`)
- **THEN** it emits no spec

#### Scenario: FieldPathResolver rejects static fields
- **WHEN** `FieldPathResolver` resolves the segment `DEFAULT` against a `Constants` candidate that has `public static String DEFAULT`
- **THEN** it emits no spec
