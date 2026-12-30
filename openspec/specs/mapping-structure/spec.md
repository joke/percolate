# mapping-structure Specification

## Purpose

Defines how the types of a source and a target decide the structure of a mapping: in which order percolate considers the possible meanings, and what each of them does with the value and its elements.

## Requirements

### Requirement: Generated methods cannot call each other without an end

A call of a generated method that passes its complete input on SHALL NOT close a cycle of generated methods. Such a mapper SHALL fail to compile.

#### Scenario: Two methods that pass the same value on
- **WHEN** a mapper declares `@Nullable C f(A a)` and `@Nullable C g(@Nullable A a)`, and no other method converts an `A`
- **THEN** the compilation fails, and the error names both methods

### Requirement: The content of a wrapper has its declared type

The generated code SHALL compile if the value that percolate puts into a container has a subtype of the element type of the target.

#### Scenario: A wrapper for a supertype in a lambda
- **WHEN** a `@Nullable A` feeds a `@Nullable List<Object>`
- **THEN** the generated code compiles, and the result has one element

### Requirement: The types decide the structure

For a source and a target without declared children and without declared branches for subtypes, percolate SHALL take the first of these cases that applies: the same type; a method for exactly this pair; a source that can be absent; a supertype; a method that fits; two sequences or two maps; a target container; a source sequence; two plain values. If this case has no solution, the compilation SHALL fail. Percolate SHALL NOT try a later case.

#### Scenario: The correct route is not possible
- **WHEN** a `@Nullable List<List<A>>` feeds a `List<List<C>>` that is not `@Nullable`
- **THEN** the compilation fails, and no other route gives a list with a different nesting

#### Scenario: The value for an ambient parameter is missing
- **WHEN** the method for this pair has an `@Ambient` parameter, and the mapper method does not supply it
- **THEN** the compilation fails, and the error names the parameter and the method

#### Scenario: Each place
- **WHEN** one pair of types occurs as a return value, a property and an element
- **THEN** percolate takes the same case at each place

#### Scenario: Declared branches
- **WHEN** a method declares branches for the subtypes of its source (see `subtype-mapping`)
- **THEN** the branches decide for a present value, and these cases decide in each branch

#### Scenario: Two maps
- **WHEN** a `Map<String, A>` feeds a `Map<String, C>`, and no method takes the map
- **THEN** percolate maps the entries, and it does not try a chain of conversions for the complete map

### Requirement: A value of the same type is used

If source and target have the same type, including the nullness at each depth, percolate SHALL use the value. It SHALL copy a `List`, `Set`, `Collection`, `Map` or array, except for the cases of `collection-modifiability`. A mark for modifiability SHALL NOT make two types different. It SHALL NOT call a method for this pair unless the binding names it, also not for the present value of a value that can be `null`.

#### Scenario: A method for equal types
- **WHEN** a mapper has `String trim(String s)`, and a `String` feeds a `String`
- **THEN** the generated code uses the value and does not call `trim`

#### Scenario: A method for equal lists
- **WHEN** a mapper has `List<String> sorted(List<String> s)`, and a `List<String>` feeds a `List<String>`
- **THEN** the generated code copies the list and does not call `sorted`

#### Scenario: A method for equal lists that can be null
- **WHEN** a mapper has `@Nullable List<String> sorted(@Nullable List<String> s)`, and a `@Nullable List<String>` feeds a `@Nullable List<String>`
- **THEN** `null` gives `null`, each other list is copied, and `sorted` is not called

#### Scenario: A mark for modifiability
- **WHEN** a mapper has `List<A> sorted(List<A> a)`, and a `List<A>` feeds an `@Unmodifiable List<A>`
- **THEN** the generated code copies and wraps the list and does not call `sorted`

### Requirement: A method for exactly this pair is called

If a method of the mapper or of a used type takes the type of the source and returns the type of the target, including the nullness, percolate SHALL call it. If the target is `@Nullable` and no such method exists, a method that takes the type of the source and returns the type of the target without `@Nullable` at the top SHALL be called in the same way, unless the source and the target without `@Nullable` are the same type. More than one method of the same rank SHALL be an ambiguity, also if percolate generates one of them. A method SHALL NOT be a candidate for its own complete source.

#### Scenario: A method for two lists
- **WHEN** a mapper has `List<C> all(List<A> a)` and `C one(A a)`, and a `List<A>` feeds a `List<C>`
- **THEN** the generated code calls `all`

#### Scenario: A method that handles null
- **WHEN** a mapper has `String text(@Nullable String s)`, and a `@Nullable String` feeds a `String`
- **THEN** the generated code calls `text`, also for `null`

#### Scenario: A method that accepts null for a target that can be null
- **WHEN** a mapper has `C conv(@Nullable A a)`, and a `@Nullable A` feeds a `@Nullable C`
- **THEN** the generated code calls `conv`, also for `null`

#### Scenario: The exact result wins
- **WHEN** a mapper has `C conv(@Nullable A a)` and `@Nullable C exact(@Nullable A a)`, and a `@Nullable A` feeds a `@Nullable C`
- **THEN** the generated code calls `exact`

#### Scenario: Two methods with a result that is never null
- **WHEN** a mapper has `C one(@Nullable A a)` and `C two(@Nullable A a)`, and a `@Nullable A` feeds a `@Nullable C`
- **THEN** the compilation fails with an ambiguity that names both methods

#### Scenario: A method with a different nullness
- **WHEN** a mapper has `C one(A a)`, and a `@Nullable A` feeds a `@Nullable C`
- **THEN** a `null` source gives `null`, and `one` is called only for a present value

#### Scenario: A nullable method beside its non-null twin
- **WHEN** a mapper declares `C one(A a)` with a `@Map`, and `@Nullable C maybe(@Nullable A a)` without one
- **THEN** `maybe` calls `one` for a present value and gives `null` for `null`

#### Scenario: Two methods for one pair
- **WHEN** a mapper has `default C c(A a)` and the generated method `C one(A a)`, and a `List<A>` feeds a `List<C>`
- **THEN** the compilation fails with an ambiguity that names both methods

### Requirement: Absence is decided before the value

If a source can be `null` or is an `Optional`, percolate SHALL map the present value with the same cases. An absent value SHALL give `null` or an empty `Optional` if the target accepts it, or the `defaultValue`. In all other cases the compilation SHALL fail. An empty sequence SHALL NOT stand for an absent value.

#### Scenario: A nullable value for a list
- **WHEN** a `@Nullable A` feeds a `List<C>` that is not `@Nullable`
- **THEN** the compilation fails

#### Scenario: An Optional for a list
- **WHEN** an `Optional<A>` feeds a `List<C>`
- **THEN** the compilation fails

#### Scenario: A nullable value for an Optional
- **WHEN** a `@Nullable Integer` feeds an `Optional<Long>`
- **THEN** `null` gives an empty `Optional`, and 1 gives an `Optional` of 1

### Requirement: A value feeds its supertype

If the target is a supertype of the source, percolate SHALL use the value and SHALL NOT call a method. A primitive value SHALL also feed each supertype of its wrapper type.

#### Scenario: A method that takes the source
- **WHEN** a mapper has `int length(String s)`, and a `String` feeds an `Object`
- **THEN** the target is the string

#### Scenario: A primitive value
- **WHEN** an `int` feeds a `Number`
- **THEN** the compilation succeeds, and the target is the same number

### Requirement: The most specific method that fits is called

If no earlier case applies, percolate SHALL call a method that accepts the source and gives the target as in Java. The method with the most specific parameter SHALL win. Two equal candidates SHALL be an ambiguity. A generated method SHALL fit only by subtypes, not by boxing or widening of a primitive.

#### Scenario: A method for a supertype
- **WHEN** a mapper declares `AnimalView map(Animal a)`, and a `Dog` feeds an `AnimalView`
- **THEN** the generated code calls `map`

#### Scenario: Two numeric methods
- **WHEN** a mapper declares `long a(Integer i)` and `Long b(int i)`
- **THEN** both methods convert their value and do not call each other

#### Scenario: A primitive parameter
- **WHEN** a mapper has `default C small(int i)` and `default C large(long i)`, and a `short` feeds a `C`
- **THEN** the generated code calls `small`

### Requirement: A sequence is mapped element by element

If source and target are sequences, percolate SHALL give exactly one element for each source element, in the order of the source, and SHALL apply the cases again to the two element types. A `Set` MAY contain fewer elements because of equal results. Percolate SHALL NOT flatten a sequence and SHALL NOT compare the depth of nesting.

#### Scenario: A helper method for a different property
- **WHEN** `C join(List<A>)` is added to a mapper with `C one(A)`
- **THEN** `List<A>` to `List<C>` still calls `one` for each element

#### Scenario: A deeper source
- **WHEN** a `List<List<A>>` feeds a `List<C>`, and no method takes a `List<A>`
- **THEN** the compilation fails

#### Scenario: A deeper target
- **WHEN** a `List<A>` with two elements feeds a `List<List<C>>`
- **THEN** the result has two inner lists with one element each

#### Scenario: A method for the inner list
- **WHEN** a `List<List<A>>` feeds a `List<C>`, and the mapper has `C first(List<A> a)`
- **THEN** the generated code calls `first` for each inner list

### Requirement: One value is wrapped

If only the target is a container, or if the target is a presence type, percolate SHALL convert the value to the content of the target and SHALL wrap the result. A sequence for one value SHALL have one element.

#### Scenario: One value for a list
- **WHEN** an `A` feeds a `List<C>`
- **THEN** the result has one element

#### Scenario: A list for an Optional of a list
- **WHEN** a `List<A>` feeds an `Optional<List<C>>`
- **THEN** the result is an `Optional` of the list with all converted elements

### Requirement: A sequence never becomes one value

If only the source is a sequence, the compilation SHALL fail unless a method of the author takes the sequence. The error SHALL name a method that solves it.

#### Scenario: A list for one value
- **WHEN** a `List<A>` feeds a `C` or an `Optional<C>`
- **THEN** the compilation fails, and the error names the signature of a possible method

### Requirement: Cost selects between conversions of plain values

If source and target are plain values, the cheapest chain of conversions SHALL win, and equal chains SHALL be an ambiguity. A built-in conversion from a `String` or to a `String` SHALL only be the first or the last step of a chain. A generated method SHALL NOT be a step of a chain.

#### Scenario: Two steps
- **WHEN** an `Integer` feeds a `long`
- **THEN** the generated code contains the shortest chain

#### Scenario: Two conversions that meet at a text
- **WHEN** one strategy converts `Integer` to `String`, and a different one converts `String` to `UUID`
- **THEN** `Integer` to `UUID` fails to compile

#### Scenario: A format without a text
- **WHEN** a binding from `OffsetDateTime` to `LocalDate` declares a `format`
- **THEN** the compilation fails, because the `format` has no effect

### Requirement: Methods do not change each other

A generated method SHALL have the same result in each mapper in which it compiles alone, independent of the other generated methods, unless one of them is a method for the pair of a part of its mapping.

#### Scenario: Two container methods
- **WHEN** a mapper declares `List<Long> a(Set<Integer> s)` and `Set<Long> b(List<Integer> s)`
- **THEN** the mapper compiles, and both methods convert each element

### Requirement: A method for the pair excludes each conversion

If a method that percolate can call takes the source and returns the target type or its box, percolate SHALL use no conversion for this pair, also if the method cannot be used because of the nullness. This SHALL apply to each conversion, a built-in one and one of a third party, and a conversion SHALL NOT state it. A method that percolate generates SHALL NOT count. A method of a used type with the same parameter types and return type as a generated method SHALL NOT count for the complete return value of this method (see "A generated method does not delegate to its equal" in `conversion-goals`). Other methods SHALL still be able to give a route. The error SHALL name the method, and SHALL say how the author can hide it (see `explicit-conversion-method`).

#### Scenario: A nullable result
- **WHEN** a `String` feeds a `Status` that is not `@Nullable`, and the mapper has `@Nullable Status parse(String s)`
- **THEN** the compilation fails, and the error says that the result can be `null`

#### Scenario: An enum
- **WHEN** an enum `Other` feeds an enum `Status` with the same constants, and the mapper has `@Nullable Status find(Other o)`
- **THEN** the compilation fails, and the error says that the result can be `null`

#### Scenario: A conversion of a third party
- **WHEN** a conversion of a third party gives a `Money` for a `Cents`, and the mapper has `@Nullable Money money(Cents c)`
- **THEN** a `Cents` for a `Money` that is not `@Nullable` fails to compile, and the author of the conversion wrote no code for this

#### Scenario: A general method
- **WHEN** an `int` feeds a `long`, and the mapper has `@Nullable Long find(Object key)`
- **THEN** the compilation fails, and the error names `find` and proposes `@OnlyByName`

#### Scenario: A general method that is hidden
- **WHEN** the same method has `@OnlyByName`
- **THEN** the mapper compiles, and the `int` is widened

#### Scenario: A narrower text
- **WHEN** a `String` feeds a `short`, and the mapper has `@Nullable Short parse(String s)`
- **THEN** the compilation fails, and the generated code does not parse a `byte`

#### Scenario: A method for a different pair
- **WHEN** a `String` feeds a `long`, and the mapper has `@Nullable Integer parse(String s)`
- **THEN** the mapper compiles and uses the built-in conversion

#### Scenario: A generated method beside the conversion
- **WHEN** the mapper has the abstract method `@Nullable String text(@Nullable Integer value)`, and an `Integer` feeds a `String`
- **THEN** the mapper compiles

#### Scenario: A used method with the types of the generated one
- **WHEN** the mapper has the abstract method `String map(UUID id)`, and a used type has `String text(UUID id)`
- **THEN** the generated body converts the `UUID` itself, and does not call `text`

#### Scenario: A general method that excluded a chain of conversions
- **WHEN** an `Integer` feeds a `long`, or a `java.util.Date` feeds a `LocalDate`, and the mapper has a `@Nullable` method for the pair with an `Object` parameter
- **THEN** the compilation fails, and the error proposes `@OnlyByName`

#### Scenario: A private method
- **WHEN** the mapper has only a `private` method for the pair
- **THEN** percolate uses the built-in conversion
