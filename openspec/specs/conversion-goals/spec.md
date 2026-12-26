# conversion-goals Specification

## Purpose

Defines the question that the engine asks: how one source becomes one target. It fixes which sources a target can use, when two questions are the same, which calls are permitted, and that the search always ends.

## Requirements

### Requirement: A goal asks how one source becomes one target

The engine SHALL solve goals. A goal SHALL consist of at most one source type, one target type, the options of its binding, the declared children of its target and the ambient values in scope. Both types SHALL include their nullness at each depth. The engine SHALL start with one goal for the return value of each generated method, and SHALL create a new goal only for a premise of a rule.

#### Scenario: A property
- **WHEN** `@Map(target = "age", source = "person.age")` binds an `int` source to a `Long` target
- **THEN** the engine asks how `int` becomes `Long`

#### Scenario: A constant
- **WHEN** a binding has a `constant` and no source
- **THEN** the goal has a target and no source

### Requirement: Equal goals have one answer

Two equal goals SHALL be solved one time for the complete mapper, and SHALL get the same rules. The place of a goal in the target SHALL NOT have an effect on the answer. The facts of the place that do have an effect SHALL be a part of the goal: if the source is the complete parameter of a generated method, if it is an element, and if the goal is below a default.

#### Scenario: Two properties with equal types
- **WHEN** two properties of a target both convert `Instant` to `ZonedDateTime` without options
- **THEN** the debug output contains one goal for both

#### Scenario: Different options
- **WHEN** two properties convert `LocalDate` to `String`, and only one of them has a `format`
- **THEN** the debug output contains two goals

### Requirement: A target uses only its declared source

A target with a declared source path SHALL use only this path. A return value, an element or a present value without a directive SHALL use the implicit source. Each other target SHALL have no source. The engine SHALL NOT select a source by its type, its name or its position.

#### Scenario: A constructor parameter without a directive
- **WHEN** a constructor has the parameter `country`, and no directive declares `country`
- **THEN** the compilation fails, also if a parameter of the method has the same type or name

#### Scenario: Two sources of one type
- **WHEN** two parameters are strings, and a directive names one of them
- **THEN** the generated code uses the named one, independent of the order

### Requirement: The only mapped parameter is the implicit source

If a method has exactly one parameter without `@Ambient`, this parameter SHALL be the implicit source of the return value. If it has none or more than one, the return value SHALL need a directive. An `@Ambient` parameter SHALL NOT be an implicit source and SHALL NOT be counted.

#### Scenario: One parameter
- **WHEN** a mapper declares `List<String> list(List<UUID> ids)` and a conversion from `UUID` to `String`
- **THEN** the generated method maps `ids`

#### Scenario: One parameter with the type of the return value
- **WHEN** a mapper declares `String text(String something)`
- **THEN** the generated method returns `something`

#### Scenario: An ambient parameter is not counted
- **WHEN** a mapper declares `String text(UUID id, @Ambient String prefix)` and a conversion from `UUID` to `String`
- **THEN** the generated method converts `id`

#### Scenario: Two mapped parameters
- **WHEN** a mapper declares `String text(UUID id, String other)` without a directive
- **THEN** the compilation fails, although `other` has the type of the return value

### Requirement: A method can have any number of parameters

A generated method SHALL be permitted to have any number of parameters. The first segment of each source path SHALL name one of them.

#### Scenario: Two parameters
- **WHEN** a method has the parameters `person` and `address`, and directives read from both
- **THEN** the generated code reads each value from the named parameter

### Requirement: Each accessor of a path is a possible source

If a segment of a source path has more than one accessor, and the accessors have different types or a different nullness, the engine SHALL solve one goal for each of them. The cost of the complete route SHALL decide.

#### Scenario: A getter and a field with different types
- **WHEN** `getAge()` returns `String`, the field `age` is an `int`, and the target is an `int`
- **THEN** the generated code reads the field

### Requirement: Declared children are never ignored

If a target has declared children, a rule SHALL supply it only from these children, or SHALL be a null-safe mapping around such a rule. Declared branches for subtypes come before them. A direct use of the source, a conversion or the call of a method SHALL NOT supply it. A conversion can pass the children on to its input. It SHALL NOT be used if the source of the target already has the type of the target, because it would ignore the source.

#### Scenario: Two properties are exchanged
- **WHEN** a method from `Point` to `Point` declares `x` from `p.y` and `y` from `p.x`
- **THEN** the generated code creates a new `Point` with the exchanged values

#### Scenario: A source that already has the target type
- **WHEN** a target declares children, and its source already has the type of the target
- **THEN** the target is built from the children, and no conversion of the source ignores them

#### Scenario: One property is replaced
- **WHEN** a method from `Point` to `Point` declares `x` from `p.x` and a constant for `y`
- **THEN** the generated code creates a new `Point` with the constant

#### Scenario: Children beside branches
- **WHEN** a method declares a branch for `Dog` and a `@Map` for each property of its target
- **THEN** a value that is no `Dog` is mapped from these children only

### Requirement: One relation decides if a value can be used

A value SHALL fit a demanded type if it is this type or a subtype, and if its nullness fits, including each type argument. The engine SHALL use this relation for a source, an argument, an ambient value and the result of a rule. The result of a method and an ambient value SHALL also fit if one type is primitive and Java accepts the assignment.

#### Scenario: A nullable result
- **WHEN** a strategy offers a `@Nullable` result for a target that is not `@Nullable`
- **THEN** the rule is refused, and the refusal is recorded for the goal

#### Scenario: The result of a method is assigned as in Java
- **WHEN** a method returns `int`, and the target is a `long`
- **THEN** the result fits without a conversion

### Requirement: A generated method does not call itself with its complete source

The engine SHALL refuse a call of a generated method inside its own body if the argument is the complete parameter or a value that was built from the complete parameter. It SHALL permit the call for a part of the parameter: a value behind an accessor, or an element.

#### Scenario: Recursion on a part
- **WHEN** `NodeView map(Node node)` has a binding from `node.next`
- **THEN** the generated code calls `map` with the next node

#### Scenario: A rebuilt parameter
- **WHEN** the only route for `List<View> map(List<A> all)` is `this.map(List.of(...))`
- **THEN** the compilation fails

### Requirement: A generated method does not delegate to its equal

The engine SHALL NOT use a method of a used type for the complete return value of a generated method if both have the same parameter types and return type.

#### Scenario: The own body is generated
- **WHEN** a mapper declares a method from `Customer` to `CustomerView`, and a used type has a method with the same types
- **THEN** the generated body creates the `CustomerView`

#### Scenario: The own body cannot be generated
- **WHEN** no other route exists for this method
- **THEN** the compilation fails

### Requirement: The search ends

The engine SHALL limit the types that a premise can demand: a part of a type of the goal, of a method signature or of a declaration that a plan reads, or one container level around such a type. A part that only a supertype names is such a part too. A premise outside this limit SHALL be a compile error that names the strategy.

#### Scenario: A recursive container type
- **WHEN** a mapper converts `class Cat extends ArrayList<Cat>` to a `List<String>`
- **THEN** the compilation ends with an error

#### Scenario: A supertype that names deeper types
- **WHEN** a mapper maps the elements of `class Rows extends ArrayList<List<List<Integer>>>`
- **THEN** the depth of these elements does not end the search with an error

#### Scenario: A strategy that always asks for more
- **WHEN** a strategy offers `T` from a `List<T>` for each `T`
- **THEN** the compilation ends with an error that names the class of the strategy
