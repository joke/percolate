# map-conversion Specification

## Purpose

Defines how percolate converts a map into a map with different types of keys or values: the conversion of each entry, the class of the result, `null`, keys that become equal, the errors and the warnings.

## Requirements

### Requirement: A map is mapped entry by entry

If a source and a target are maps, and no earlier case of `mapping-structure` applies, percolate SHALL convert each key and each value with the cases of `mapping-structure`. The result SHALL be a new map. Percolate SHALL put the entries into it in the order of the source.

#### Scenario: Different values
- **WHEN** a `Map<String, A>` feeds a `Map<String, C>`, and the mapper has `C one(A a)`
- **THEN** the result has the same keys in the same order, and `one` is called for each value

#### Scenario: Different keys
- **WHEN** a `Map<String, Integer>` with the key `"7"` feeds a `Map<Integer, Integer>`
- **THEN** the result has the key 7 with the same value

#### Scenario: Different keys and values
- **WHEN** a `Map<UUID, A>` feeds a `Map<String, C>`
- **THEN** each key is a text, and each value is a `C`

#### Scenario: Only the class is different
- **WHEN** a `HashMap<String, A>` feeds a `LinkedHashMap<String, A>`
- **THEN** the result is a new `LinkedHashMap` with the same entries

#### Scenario: An empty map
- **WHEN** the source has no entries
- **THEN** the result is an empty map

### Requirement: Maps can be nested

A key or a value SHALL be mapped as any other pair of types, also if it is a container or a map. The generated code SHALL compile at each place that can hold the target: a return value, a property, an element, the content of an `Optional` and the value of a map.

#### Scenario: A list as the value
- **WHEN** a `Map<String, List<A>>` feeds a `Map<String, List<C>>`
- **THEN** each list is mapped element by element

#### Scenario: A map as the value
- **WHEN** a `Map<String, Map<String, A>>` feeds a `Map<String, Map<String, C>>`
- **THEN** the generated code compiles, and each inner map is mapped entry by entry

#### Scenario: A map in a list and in an Optional
- **WHEN** a `List<Map<String, A>>` feeds a `List<Map<String, C>>`, or an `Optional<Map<String, A>>` feeds an `Optional<Map<String, C>>`
- **THEN** the generated code compiles without a warning, and each map is mapped entry by entry

#### Scenario: A value that is built with setters
- **WHEN** the conversion of a value needs statements, such as the setters of a JavaBean
- **THEN** the generated code compiles, and each value is built

### Requirement: The last entry wins for equal keys

If two keys of the source become equal through their conversion, the result SHALL contain the value of the last of these entries in the order of the source. The generated code SHALL NOT throw for this, and percolate SHALL NOT report it.

#### Scenario: Two texts for one number
- **WHEN** a `LinkedHashMap` with the entries `"1"` to 1, `"3"` to 3 and `"01"` to 2 feeds a `Map<Integer, Integer>`
- **THEN** the result is `{1=2, 3=3}`

#### Scenario: The author merges the entries
- **WHEN** the mapper also has a method that takes the source map and returns the target map
- **THEN** the generated code calls this method for the complete map

### Requirement: The type of the target selects the class of the result

For a target that is a map interface of the JDK, percolate SHALL create a class that implements it: a `LinkedHashMap` for `Map` and `SequencedMap`, a `TreeMap` for `SortedMap` and `NavigableMap`, a `ConcurrentHashMap` for `ConcurrentMap`, and a `ConcurrentSkipListMap` for `ConcurrentNavigableMap`. For a target that is a class, percolate SHALL create this class.

#### Scenario: A plain map
- **WHEN** a `Map<String, A>` feeds a `Map<String, C>`
- **THEN** the result is a `LinkedHashMap` and has the order of the source

#### Scenario: A sorted map
- **WHEN** a `Map<String, Integer>` with the keys `"3"` and `"1"` feeds a `SortedMap<Integer, Integer>`
- **THEN** the result is a `TreeMap` with the keys 1 and 3 in this order

#### Scenario: A class of the JDK
- **WHEN** the target is a `LinkedHashMap`, a `HashMap`, a `TreeMap` or a `ConcurrentHashMap`
- **THEN** the result has exactly this class

#### Scenario: A map with enum keys
- **WHEN** a `Map<String, A>` feeds an `EnumMap<Color, C>`
- **THEN** the result is an `EnumMap` for `Color`

#### Scenario: A comparator of the source
- **WHEN** a `TreeMap<String, A>` that ignores the case of its keys feeds a `SortedMap<String, C>`
- **THEN** the result has the natural order of its keys

### Requirement: A class is created with its constructor

A target that is a class SHALL be created with its constructor without parameters. An `EnumMap` SHALL be created for the class of its key. If the class is abstract, or if the generated class cannot access such a constructor, the compilation SHALL fail unless a method of the author gives the target. The same SHALL apply to an interface that is not a map interface of the JDK.

#### Scenario: An own class
- **WHEN** a class `Names<T>` implements `Map<String, T>` and has a constructor without parameters, and a `Map<String, A>` feeds a `Names<C>`
- **THEN** the result is a `Names<C>` with each converted value

#### Scenario: A class without such a constructor
- **WHEN** the target is a class that implements `Map` and has only a static factory, and no method gives this type
- **THEN** the compilation fails, and the error says that a method is necessary

#### Scenario: An own interface
- **WHEN** the target is an interface that extends `Map`, and no method gives this type
- **THEN** the compilation fails, and the error says that a method is necessary

#### Scenario: A method gives the map
- **WHEN** the mapper has a method that takes the source map and returns the class with the static factory
- **THEN** the generated code calls this method

### Requirement: A wildcard of a class target must name a type that the class accepts

For a class with a wildcard as a type argument, percolate SHALL write the bound of the wildcard, or `Object`, in its place. A type parameter SHALL accept it only if it has no bound, or bounds without type arguments that this type satisfies. The key of an `EnumMap` SHALL be an enum. Else the compilation SHALL fail unless a method of the author gives the target.

#### Scenario: A wildcard that the class accepts
- **WHEN** a class `Bounded<T extends Number>` implements `Map<String, T>`, and the target is `Bounded<? extends Integer>` or `Bounded<? super Integer>`
- **THEN** the result is a `Bounded` with each value

#### Scenario: A wildcard that the class does not accept
- **WHEN** the target is `Bounded<?>`, `Bounded<? extends Object>`, `EnumMap<?, C>` or `EnumMap<? extends Enum<?>, C>`, and no method gives this type
- **THEN** the compilation fails with one error that says to add a method or to write a type argument

### Requirement: Null keys and null values follow the rules for elements

The key and the value of a map SHALL each have a nullness, from the annotations and the null marking at the declaration of the type (see `nullability`). A `null` key or a `null` value SHALL follow the rules for a `null` element of a list (see `container-expansion`). It SHALL stay `null` if the target permits it. If the target does not permit it, the compilation SHALL fail.

#### Scenario: Only the values can be null
- **WHEN** a `Map<@NonNull String, @Nullable Integer>` feeds a `Map<@NonNull String, @Nullable Long>`
- **THEN** a `null` value gives an entry with the value `null`

#### Scenario: Keys and values can be null
- **WHEN** a `Map<@Nullable Integer, @Nullable String>` feeds a `Map<@Nullable Long, @Nullable C>`
- **THEN** a `null` key gives the key `null`, a `null` value gives the value `null`, and no conversion is called for `null`

#### Scenario: The target is never null
- **WHEN** a `Map<@Nullable String, @Nullable String>` feeds a `Map<String, String>` in null-marked code
- **THEN** the compilation fails

#### Scenario: Only the target permits null
- **WHEN** a `Map<String, String>` feeds a `Map<String, @Nullable String>` in null-marked code
- **THEN** the compilation succeeds, and the result is a new map with the same entries

#### Scenario: Code without null marking
- **WHEN** a source and a target without null marking are `Map<String, A>` and `Map<String, C>`, and `percolate.nullness.default` is `nullable`
- **THEN** a `null` value gives an entry with the value `null`

#### Scenario: The map itself can be null
- **WHEN** a `@Nullable Map<String, A>` feeds a `@Nullable Map<String, C>`
- **THEN** `null` gives `null`, and each other map is mapped entry by entry

### Requirement: A known class that refuses the declared content gives a warning

If percolate creates a class of the JDK that refuses `null` for a key or a value, and the target declares this part as `@Nullable`, percolate SHALL give a warning. It SHALL also give a warning if it creates a sorted map of the JDK and the key is not `Comparable`. The mapper SHALL still be generated. The warning SHALL name the target, the class, and the key or the value.

#### Scenario: A concurrent map with nullable values
- **WHEN** a `Map<String, @Nullable A>` feeds a `ConcurrentMap<String, @Nullable C>`
- **THEN** the mapper is generated, and one warning says that a `ConcurrentHashMap` does not accept a `null` value

#### Scenario: A sorted map with nullable values
- **WHEN** a `Map<String, @Nullable A>` feeds a `SortedMap<String, @Nullable C>`
- **THEN** there is no warning, because a `TreeMap` accepts a `null` value

#### Scenario: Keys that have no order
- **WHEN** the target is a `SortedMap<C, String>`, and `C` is not `Comparable`
- **THEN** the mapper is generated, and one warning says that a `TreeMap` needs keys that are `Comparable`

#### Scenario: A class that percolate does not know
- **WHEN** the target is an own class that implements `Map` and refuses `null`, and its value is `@Nullable`
- **THEN** percolate gives no warning

#### Scenario: A method gives the map
- **WHEN** a method of the author gives the `ConcurrentMap<String, @Nullable C>`
- **THEN** percolate gives no warning

### Requirement: The source can be a subtype of Map

A source that is a subtype of `Map` SHALL be mapped with the types that it gives to the key and the value of `Map`. A raw map SHALL NOT be mapped entry by entry, as a source or as a target.

#### Scenario: A sorted source
- **WHEN** a `TreeMap<String, A>` feeds a `Map<String, C>`
- **THEN** the result has the order of the `TreeMap`

#### Scenario: A class with one type argument
- **WHEN** a class `Names<T>` implements `Map<String, T>`, and a `Names<A>` feeds a `Map<String, C>`
- **THEN** each value is converted, and the keys stay

#### Scenario: A raw source
- **WHEN** a raw `Map` feeds a `Map<String, C>`, and no method gives this type
- **THEN** the compilation fails

### Requirement: An error names the key or the value

If the key or the value of a map cannot be converted, the error SHALL say if it is a key or a value, and SHALL name the target and both types.

#### Scenario: No conversion for the value
- **WHEN** a `Map<String, A>` feeds the target `prices` of the type `Map<String, C>`, and nothing converts an `A` to a `C`
- **THEN** the error names a value of the target `prices`, `A` and `C`

#### Scenario: No conversion for the key
- **WHEN** a `Map<A, String>` feeds the target `prices` of the type `Map<C, String>`, and nothing converts an `A` to a `C`
- **THEN** the error names a key of the target `prices`, `A` and `C`

#### Scenario: A value inside of a list
- **WHEN** the value that cannot be converted is in a map that is an element of the target `groups`
- **THEN** the error names a value of an element of the target `groups`

#### Scenario: A method with a checked exception
- **WHEN** the only conversion of a value is a method that declares a checked exception
- **THEN** the compilation fails with the error that applies to an element of a list
