# Spec Delta

## MODIFIED Requirements

### Requirement: GetterPathResolver built-in

The `percolate-strategies-builtin` module SHALL ship `io.github.joke.percolate.builtins.accessor.GetterPathResolver` implementing `Accessor` and annotated `@AutoService(Extension.class)`.

`GetterPathResolver.accessors(parent, segment, ctx)` SHALL, for one segment of a source path and the type use of its parent:

1. Read the members of the parent with `ctx.members`, and give nothing when none matches.
2. Probe for a JavaBean accessor method on the parent type, in this order:
   - `get<Segment>()` where `<Segment>` is the segment with its first character upper-cased (zero parameters, non-Object-class).
   - `is<Segment>()` where `<Segment>` is as above (zero parameters, return type is `boolean` / `java.lang.Boolean`, non-Object-class).
3. If neither matches, give nothing.
4. On match, return one `Read`: label `<methodName>()`, weight `Weights.STEP_GETTER`, result the type that the member has for this use of the parent (see `member-access`), and codegen rendering `<parent>.<methodName>()`.

`GetterPathResolver` SHALL ignore methods declared on `java.lang.Object`. It SHALL NOT read a static method.

#### Scenario: GetterPathResolver matches a JavaBean getter
- **WHEN** `GetterPathResolver` resolves the segment `lastName` against a `Person` candidate that has `String getLastName()`
- **THEN** it gives a single `Read`
- **AND** the result type of the read is `String`
- **AND** the codegen renders `<parent>.getLastName()`
- **AND** the `weight` of the read equals `Weights.STEP_GETTER`
- **AND** its codegen reads from a `Person`

#### Scenario: GetterPathResolver matches an `is` accessor for boolean
- **WHEN** `GetterPathResolver` resolves the segment `active` against a `Person` candidate that has `boolean isActive()`
- **THEN** it gives a single `Read`
- **AND** the codegen renders `<parent>.isActive()`
- **AND** the `weight` of the read equals `Weights.STEP_GETTER`
- **AND** the label of the read is `isActive()`

#### Scenario: GetterPathResolver rejects parameterized overloads
- **WHEN** `GetterPathResolver` resolves the segment `name` against a `Person` candidate that has both `String getName(String suffix)` and no zero-arg `getName()`
- **THEN** it gives no read

#### Scenario: GetterPathResolver ignores Object methods
- **WHEN** `GetterPathResolver` resolves the segment `class` against an `Object` candidate
- **THEN** it gives no read even though `Object.getClass()` exists

#### Scenario: GetterPathResolver returns empty for non-declared parents
- **WHEN** `GetterPathResolver` resolves the segment `length` against an `int[]` candidate (array, not declared)
- **THEN** it gives no read

### Requirement: MethodPathResolver built-in

The `percolate-strategies-builtin` module SHALL ship `io.github.joke.percolate.builtins.accessor.MethodPathResolver` implementing `Accessor` and annotated `@AutoService(Extension.class)`.

`MethodPathResolver.accessors(parent, segment, ctx)` SHALL, for one segment of a source path and the type use of its parent:

1. Read the members of the parent with `ctx.members`, and give nothing when none matches.
2. Probe for a zero-arg method that is not static and is named exactly the segment on the parent type, ignoring methods declared on `java.lang.Object`.
3. If not matched, give nothing.
4. On match, return one `Read`: label `<segment>()`, weight `Weights.STEP_METHOD`, result the type that the member has for this use of the parent (see `member-access`), and codegen rendering `<parent>.<segment>()`.

`MethodPathResolver` SHALL apply uniformly to any `DECLARED` parent type — records, plain classes, interfaces, abstract classes. It SHALL NOT gate on `ElementKind.RECORD`. Records continue to work because their canonical accessors fit the `no-arg method whose simple name equals segment` predicate.

#### Scenario: MethodPathResolver matches a canonical record accessor
- **WHEN** `MethodPathResolver` resolves the segment `x` against a `PointRecord` candidate that is a `record PointRecord(int x, int y)`
- **THEN** it gives a single `Read`
- **AND** the result type of the read is `int`
- **AND** the codegen renders `<parent>.x()`
- **AND** the `weight` of the read equals `Weights.STEP_METHOD`
- **AND** the label of the read is `x()`

#### Scenario: MethodPathResolver matches a fluent-style accessor on a non-record class
- **WHEN** `MethodPathResolver` resolves the segment `street` against an `Address` candidate that is a plain class with `String street() { return street; }`
- **THEN** it gives a single `Read`
- **AND** the result type of the read is `String`
- **AND** the codegen renders `<parent>.street()`

#### Scenario: MethodPathResolver rejects parameterised methods
- **WHEN** `MethodPathResolver` resolves the segment `name` against a `Person` candidate that has only `String name(String suffix)` and no zero-arg overload
- **THEN** it gives no read

#### Scenario: MethodPathResolver ignores Object methods
- **WHEN** `MethodPathResolver` resolves the segment `toString` against an `Object` candidate
- **THEN** it gives no read even though `Object.toString()` exists

#### Scenario: MethodPathResolver returns empty for non-declared parents
- **WHEN** `MethodPathResolver` resolves the segment `length` against an `int[]` candidate (array, not declared)
- **THEN** it gives no read

### Requirement: FieldPathResolver built-in

The `percolate-strategies-builtin` module SHALL ship `io.github.joke.percolate.builtins.accessor.FieldPathResolver` implementing `Accessor` and annotated `@AutoService(Extension.class)`.

`FieldPathResolver.accessors(parent, segment, ctx)` SHALL, for one segment of a source path and the type use of its parent:

1. Read the members of the parent with `ctx.members`, which gives only the members that the generated class can use, and give nothing when none matches.
2. Probe for a field on the parent type whose name equals the segment and that is not static.
3. If not matched, give nothing.
4. On match, return one `Read`: label `.<segment>` (a leading-dot field-read label, e.g. `.value`), weight `Weights.STEP_FIELD`, result the type that the field has for this use of the parent, and codegen rendering `<parent>.<segment>` (a field read with no parentheses).

#### Scenario: FieldPathResolver matches a public field
- **WHEN** `FieldPathResolver` resolves the segment `value` against a `Box` candidate that has `public String value`
- **THEN** it gives a single `Read`
- **AND** the codegen renders `<parent>.value`
- **AND** the `weight` of the read equals `Weights.STEP_FIELD`
- **AND** its codegen reads from a `Box`

#### Scenario: FieldPathResolver rejects private fields
- **WHEN** `FieldPathResolver` resolves the segment `lastName` against a `Person` candidate that has `private String lastName` (Lombok `@Value`)
- **THEN** it gives no read

#### Scenario: FieldPathResolver rejects static fields
- **WHEN** `FieldPathResolver` resolves the segment `DEFAULT` against a `Constants` candidate that has `public static String DEFAULT`
- **THEN** it gives no read
