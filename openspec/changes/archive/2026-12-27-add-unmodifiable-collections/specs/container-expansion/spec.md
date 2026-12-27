# Spec Delta

## MODIFIED Requirements

### Requirement: A source container never becomes a target

If a source and a target have the same content, and the target is a `List`, `Set`, `Collection`, `Map` or an array, the generated code SHALL make a new container, also if the target is only a supertype of the container and SHALL keep the order of the source. It SHALL NOT assign the source, unless the source and the target are both marked as unmodifiable (see `collection-modifiability`). The elements SHALL be passed on.

#### Scenario: Each kind of container
- **WHEN** the source and the target have the same type `List<A>`, `Set<A>`, `Collection<A>`, `Map<K, V>` or `A[]`
- **THEN** the generated code is `new ArrayList<>(s)`, `new LinkedHashSet<>(s)`, `new ArrayList<>(s)`, `new LinkedHashMap<>(s)` or `s.clone()`

#### Scenario: A change of the source
- **WHEN** a caller adds an element to the source list after the mapping
- **THEN** the target does not contain this element

#### Scenario: A container in a bean
- **WHEN** a property `List<String>` feeds a constructor parameter, a builder method or a setter with the type `List<String>`
- **THEN** the target gets a copy

#### Scenario: A nullable container
- **WHEN** a mapper declares `@Nullable List<String> m(@Nullable List<String> s)`
- **THEN** a `null` source gives `null`, and each other source gives a copy

#### Scenario: An array of a primitive type and a wildcard
- **WHEN** a mapper declares `int[] m(int[] s)` or `List<? extends Number> m(List<? extends Number> s)`
- **THEN** the compilation succeeds, and the target gets a copy

#### Scenario: Nested containers
- **WHEN** a mapper declares `List<List<String>> m(List<List<String>> s)`
- **THEN** the outer list is new, and the inner lists are passed on

#### Scenario: A target that hides the container
- **WHEN** a mapper declares `Object m(List<String> s)`
- **THEN** the target is a copy of the list

#### Scenario: Both are unmodifiable
- **WHEN** a mapper declares `@Unmodifiable List<String> m(@Unmodifiable List<String> s)`
- **THEN** the generated code is `return s;`

### Requirement: A container with a different element nullness is mapped by element

If a container of non-null elements feeds a container of nullable elements, the generated code SHALL make a new container. It SHALL NOT contain a mapping that returns its own parameter.

#### Scenario: A list
- **WHEN** a mapper declares `List<@Nullable String> m(List<String> s)`
- **THEN** the generated code collects the elements of `s` into a new `ArrayList` and calls no conversion

#### Scenario: The result of a method
- **WHEN** `List<String> names(Person p)` is the only route to a `List<@Nullable String>`
- **THEN** the generated code copies the result of `names`
