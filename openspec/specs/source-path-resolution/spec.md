# Source Path Resolution Spec

## Purpose

This spec defines source-path-segment resolution: the `Accessor` implementations (the `Getter` / `Method` / `Field` path resolvers) that turn one segment of a `@Map` source path (like `person.address.street`) into a typed accessor. Each resolver answers one segment with a `Read`; the engine reads the path segment by segment from the parameter.

## Requirements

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

### Requirement: Weight constants for path-segment access

The `percolate-spi` module's `io.github.joke.percolate.spi.Weights` class SHALL declare three `public static final int` constants encoding the relative cost of the three built-in path-segment access shapes:

```java
public static final int STEP_GETTER = STEP;   // getX() / isX()
public static final int STEP_METHOD = 2 * STEP;   // foo() — records or fluent style
public static final int STEP_FIELD  = 3 * STEP;   // direct field access
```

The numeric ordering encodes precedence: lower number means "preferred when multiple resolvers match the same `(parentType, segment)` pair." `Weights.STEP` is `1000`. If the accessors of one segment have different types, the descent SHALL continue with the output of the accessor that has the lowest weight, independent of the order in which the resolvers are asked.

#### Scenario: Weight constants declare the access-shape ordering
- **WHEN** `Weights.STEP_GETTER`, `Weights.STEP_METHOD`, and `Weights.STEP_FIELD` are inspected
- **THEN** `Weights.STEP_GETTER < Weights.STEP_METHOD < Weights.STEP_FIELD`
- **AND** all three are `public static final int`

#### Scenario: Pre-existing Weights.STEP remains for external compatibility
- **WHEN** `Weights.STEP` is referenced from any non-built-in resolver
- **THEN** the constant still resolves, and its value is `1000`

#### Scenario: A getter and a field have different types
- **WHEN** a source type has `public UUID name` and `String getName()`, and a binding reads the segment `name`
- **THEN** the generated code calls `getName()`

### Requirement: A nullable step makes the path nullable

If a step of a source path is `NULLABLE`, each later step SHALL be `NULLABLE`. The generated code SHALL give `null` for the path if that step is `null`, and SHALL NOT throw. A primitive value after a nullable step SHALL have its wrapper type. The rule SHALL apply to each accessor, also of a third party. The code for the absent object SHALL come from the strategy that maps a value that can be absent, and not from the accessor or the engine.

#### Scenario: A nullable step feeds a nullable target
- **WHEN** the source is `s.u.a`, `getU()` is `@Nullable`, and the target is `@Nullable`
- **THEN** the generated code gives `null` when `getU()` returns `null`

#### Scenario: A nullable step feeds a non-null target
- **WHEN** the source is `s.u.a`, `getU()` is `@Nullable`, the target is non-null, and the binding has no default
- **THEN** the compilation fails

#### Scenario: A nullable step with a default
- **WHEN** the same binding declares a `defaultValue`
- **THEN** the target gets the default when `getU()` returns `null`

#### Scenario: A primitive after a nullable step
- **WHEN** the source is `s.u.count`, `getU()` is `@Nullable`, and `getCount()` returns `int`
- **THEN** the value of the path is a `@Nullable Integer`

#### Scenario: An accessor of a third party
- **WHEN** an accessor of a third party reads `node.get("x")`, and the node is `@Nullable`
- **THEN** the generated code gives `null` for an absent node

#### Scenario: A path without a nullable step
- **WHEN** no step of the path is `NULLABLE`
- **THEN** the generated code is a plain chain of accessors

### Requirement: A path is read segment by segment

The engine SHALL read a source path from its first segment, and SHALL ask all accessors for each segment with the type of the value before it. It SHALL continue from each accessor with a different type or nullness. The first segment SHALL name a parameter of the method.

#### Scenario: Two segments
- **WHEN** a binding reads `p.address.street`
- **THEN** the generated code calls `getAddress()` and then `getStreet()` on its result

#### Scenario: A getter and a field with one type
- **WHEN** a segment `name` has the accessor `getName()` and a public field with the same type and nullness
- **THEN** the generated code calls `getName()`, independent of the order of the accessors

### Requirement: A built-in accessor states the member that it reads

Each `Read` of `GetterPathResolver`, `MethodPathResolver` and `FieldPathResolver` SHALL state the method or the field that its code reads. An error about this read SHALL stand at the declaration of this member.

#### Scenario: A property with a getter
- **WHEN** the segments `name` and `getName` are read from a class with `getName()`
- **THEN** both reads state the same method

#### Scenario: A property with a getter and a field
- **WHEN** the segment `name` is read from a class with `getName()` and a public field `name`
- **THEN** one read states the method, and one states the field

#### Scenario: A value after an absent parent
- **WHEN** the segment `name` is read from a parent that can be absent
- **THEN** the result of the read is `NULLABLE`, and the read states the same member as for a present parent

### Requirement: A getter is named by its prefix and its result

In each built-in strategy, a method without parameters SHALL be a getter only if its name is `get<X>`, or `is<X>` with a `boolean` or `Boolean` result. `GetterPathResolver` SHALL list a getter under the name of its property. `MethodPathResolver` SHALL list each other method that it can read and that gives a value under the name of the method, but not `clone`, `hashCode` or `toString`. Neither SHALL list a static method.

#### Scenario: A getter with is
- **WHEN** a class has `boolean isActive()`
- **THEN** the list of its properties has `active`, and not `isActive`

#### Scenario: A name with is and a different result
- **WHEN** a class has `String isOpen()`, and a path names a property that the class does not have
- **THEN** the error lists `isOpen`, and no `open`

#### Scenario: An unread method with is
- **WHEN** the level of the source is `ERROR`, the source is an interface with `String isOpen()`, and no path reads it
- **THEN** the message names `person.isOpen`

#### Scenario: A read method with is
- **WHEN** the level of the source is `ERROR`, the source is an interface with `String isOpen()`, and a path reads `person.isOpen`
- **THEN** the mapper compiles, and the generated code calls `isOpen()`

#### Scenario: A builder of a class with such a method
- **WHEN** an abstract class has `String isOpen()` and no field `open`, and its builder has `isOpen(String)` and `open(String)`
- **THEN** `isOpen` and `open` are two properties of the target, and completeness demands both

#### Scenario: A static getter in the list of properties
- **WHEN** a class has `static String getDefault()`, and a path names a property that the class does not have
- **THEN** the error lists no `default`

#### Scenario: A field beside a static getter
- **WHEN** the level of the source is `ERROR`, and the source has the private field `count`, the method `static int getCount()` and no other way to read `count`
- **THEN** percolate does not ask for `count`
