# behaviour-matrix Specification

## Purpose

Fixes the observable behaviour of generated mappers with small mappers that are compiled and run, so that a change of the engine or of the strategies shows each difference in behaviour. It also keeps an exact list of the known differences between the present and the intended behaviour.

## Requirements

### Requirement: Each row is compiled and run

The matrix SHALL compile the mapper of each row with the real processor and the built-in strategies. If the mapper compiles, the matrix SHALL run it and compare the returned value. A row SHALL NOT compare generated source text or the text of a diagnostic.

#### Scenario: A mapper that compiles
- **WHEN** a row maps a `List<A>` with the elements 1 and 2 to a `List<C>`
- **THEN** the outcome of the row is the returned list, with one converted element for each source element

#### Scenario: A mapper that percolate refuses
- **WHEN** a row maps a `List<A>` to a single `C`, and no method of the mapper takes the list
- **THEN** the outcome of the row is "refused"

### Requirement: Failures of different kinds are different outcomes

The matrix SHALL give a different outcome for a mapper that percolate refuses, for generated code that does not compile, for an internal failure of the processor, and for generated code that throws. An error in the row itself SHALL fail the test and SHALL NOT count as an outcome.

#### Scenario: Generated code does not compile
- **WHEN** percolate reports no error, but javac reports an error in the generated class
- **THEN** the outcome is "invalid code" and not "refused"

#### Scenario: The processor fails internally
- **WHEN** percolate reports that the code generation failed
- **THEN** the outcome is "crash" and not "refused"

#### Scenario: A spelling error in a row
- **WHEN** a type in the source text of a row does not exist
- **THEN** the test fails and shows the error of javac, also if the row expects "refused"

### Requirement: A row states the intended behaviour

The expected outcome of a row SHALL be the intended behaviour. If the present outcome is different, the row SHALL also state the present outcome. The test SHALL fail if the outcome is not the present outcome of such a row, or not the expected outcome of any other row.

#### Scenario: A known difference stays
- **WHEN** a row expects "refused", states the present outcome `[C1, C2, C3]`, and the mapper returns `[C1, C2, C3]`
- **THEN** the test passes, and its name shows that this is a known difference

#### Scenario: A known difference is corrected
- **WHEN** the mapper of that row is refused after a change
- **THEN** the test fails until the author removes the present outcome from the row

#### Scenario: A known difference changes into a different wrong result
- **WHEN** the mapper of that row returns `[C1]` after a change
- **THEN** the test fails

### Requirement: The matrix covers the structure of a mapping

The matrix SHALL contain rows for equal nesting, a deeper source, a deeper target, one value to a container, a container to one value, and combinations of `Optional` with a sequence. For each case in which a method of the mapper can take over a part of the mapping, it SHALL contain the row with this method and the row without it.

#### Scenario: A helper method for a different property
- **WHEN** a mapper has `C c(A)`, and `C join(List<A>)` is added
- **THEN** a row expects that `List<A>` to `List<C>` still gives one element for each source element

#### Scenario: A deeper source
- **WHEN** a `List<List<A>>` feeds a `List<C>`, and only `C c(A)` exists
- **THEN** a row expects "refused"

#### Scenario: A deeper target
- **WHEN** a `List<A>` with the elements 1 and 2 feeds a `List<List<C>>`
- **THEN** a row expects `[[C1], [C2]]`

### Requirement: The matrix covers absence

The matrix SHALL contain rows for a source that can be `null` or an empty `Optional`, with a target that accepts absence, with a target that does not, and with a `defaultValue`. It SHALL run them with a present value, and with an absent value where the mapper compiles.

#### Scenario: A nested list that can be null
- **WHEN** a `@Nullable List<List<A>>` feeds a `List<List<C>>` that is not `@Nullable`
- **THEN** a row expects "refused", and no row accepts a result that lost the nesting

#### Scenario: A default and a value that is present
- **WHEN** a mapping has a `defaultValue` and a two-digit year in its `format`, and the source is 1950-06-07
- **THEN** a row expects 1950-06-07

### Requirement: The place of a conversion has no effect

The matrix SHALL run each selected pair of types as a return value, a constructor property, a setter property, a nested property, an element of a list and the content of an `Optional`. It SHALL expect the same converted value at each place that can hold the pair.

#### Scenario: One pair at each place
- **WHEN** the pair `Integer` to `Long` is run at each place with the value 1
- **THEN** each row expects the value 1

### Requirement: Methods that compile alone compile together

The matrix SHALL contain mappers with more than one generated method. The expected outcome of a method SHALL be the same as in a mapper that contains only this method.

#### Scenario: Two container methods
- **WHEN** a mapper declares `List<Long> a(Set<Integer>)` and `Set<Long> b(List<Integer>)`
- **THEN** a row expects that both methods convert their elements

### Requirement: Each declaration has an effect or is an error

The matrix SHALL contain rows for `@Map` declarations that compete with a simpler route. The expected outcome SHALL show the effect of the declaration, or SHALL be "refused".

#### Scenario: Two properties are exchanged
- **WHEN** a mapper from `A` to `A` declares `x` from `a.y` and `y` from `a.x`
- **THEN** a row expects an object with exchanged values, and not the source object

#### Scenario: A target and a part of it are both declared
- **WHEN** a mapper declares a source for `a` and a source for `a.x`
- **THEN** a row expects "refused"

### Requirement: The matrix is independent of the implementation

A row SHALL use only the annotations of percolate and the generated class. The matrix and its runner SHALL NOT use a type of the engine or of the strategy SPI, except the processor class that the runner starts. The rows SHALL be fixed examples, and no value SHALL be random.

#### Scenario: The engine is replaced
- **WHEN** a later change replaces the engine and the strategy SPI
- **THEN** the matrix compiles without a change, and only the present outcomes of known differences can change

### Requirement: The matrix covers subtypes

The matrix SHALL contain rows for a source of each declared subtype, a subtype of a declared subtype, a value without a branch, and an absent source. It SHALL run each of them for each generated form.

#### Scenario: The same result for each form
- **WHEN** one mapper is compiled with `--release 11`, 17 and 21
- **THEN** each source value gives the same result

#### Scenario: A value without a branch
- **WHEN** a row passes a subtype that no branch declares
- **THEN** the row expects the result of the "otherwise"

### Requirement: The matrix covers mappings of equal names

The matrix SHALL contain rows for a `@MapAll` with each form of construction, with a `@Map` and with an `@Ignore` for one property, with a nested target, and with two sources. For a duplicate between two sources, it SHALL contain a row with a declaration that resolves it and a row without one.

#### Scenario: The same result as single declarations
- **WHEN** one row uses `@MapAll`, and a second row uses a `@Map` for each property
- **THEN** both rows expect the same value

#### Scenario: Two sources with one equal name
- **WHEN** two parameters and the target have `id`
- **THEN** a row without a `@Map` for `id` expects "refused", also with the two `@MapAll` in the opposite order

### Requirement: The matrix covers texts and numbers

The matrix SHALL contain a row to a text and a row from a text for each type that has a built-in form, and rows with a wrong text. It SHALL contain these conversions for an element, for a value that can be absent, and beside a method of the author. For each number that feeds a `BigInteger` or a `BigDecimal`, it SHALL contain a row.

#### Scenario: A round trip
- **WHEN** a row maps a value to a text, and a second row maps this text back
- **THEN** the second row expects the first value

#### Scenario: A wrong text
- **WHEN** a row maps the text `x` to a `UUID`
- **THEN** the row expects that the generated code throws

#### Scenario: A method is added
- **WHEN** a row maps a `UUID` to a `String`, and a second row adds methods that also give this route
- **THEN** the second row expects the result of the methods

### Requirement: The matrix covers maps

The matrix SHALL contain rows for a `Map` with a different value, a different key and both, with nested containers, with keys and values that can be `null`, with keys that become equal, and with each way to create the class of the result. For a method that takes the complete map, it SHALL contain the row with this method and the row without it.

#### Scenario: Keys that become equal
- **WHEN** the keys `"1"` and `"01"` feed keys of the type `Integer`
- **THEN** a row expects one entry with the value of the last one

#### Scenario: The class of the result
- **WHEN** the target is `Map`, `SortedMap`, `ConcurrentMap`, `LinkedHashMap`, `EnumMap` or an own class
- **THEN** a row for each expects the entries and the class of the result

#### Scenario: A map at each place
- **WHEN** one pair of map types is run as a return value, a property, an element, the content of an `Optional` and the value of a map
- **THEN** each row expects the same converted map

#### Scenario: A method for the complete map
- **WHEN** a mapper has `C one(A)`, and a method from `Map<String, A>` to `Map<String, C>` is added
- **THEN** a row expects the result of this method

### Requirement: The matrix covers changes of a result

The matrix SHALL contain rows that change the returned collection. It SHALL run them for `List`, `Set`, `Collection` and `Map`, each with a copy. It SHALL run them for `List`, `Set` and `Map` with a conversion, and for `List` and `Set` with one wrapped value. A `Collection` has no element conversion, so its rows are copies. It SHALL run each of them without a mark and with a mark for unmodifiable.

#### Scenario: Without a mark
- **WHEN** a row adds an element to a result without a mark
- **THEN** the row expects that the change is accepted, for each route

#### Scenario: With a mark
- **WHEN** a row adds an element to a result that is marked as unmodifiable
- **THEN** the row expects that the change is refused, for each route

#### Scenario: A later change of the source
- **WHEN** a row changes the source after the mapping
- **THEN** the row expects that the result stays as it was

### Requirement: The matrix covers unmapped properties

The matrix SHALL contain rows for each side with each level, set by the option, by the mapper and by the method. For the source, it SHALL contain rows for a record, a class with getters, a class with public fields, an interface and a class with a superclass. Each row SHALL state if the mapper is refused, has a warning, or has no message.

#### Scenario: The same mapper with each level
- **WHEN** three rows differ only in the level of the source, and nothing reads one property
- **THEN** the rows expect "refused", a warning and no message, and the two generated mappers give the same value

#### Scenario: A property that is left out
- **WHEN** a row adds an `@Ignore` for the property
- **THEN** the row expects no message at each level

### Requirement: The matrix covers an object laid over a second one

The matrix SHALL contain rows for a `@MapAll` with an `over` for each form of construction, for a nested target, and for a `null` in the patch. It SHALL contain a row for a name that is different in the two objects with the `@Map` for it, and the row without this `@Map`.

#### Scenario: The same result as single declarations
- **WHEN** one row uses an `over`, and a second row uses a `@Map` for each property
- **THEN** both rows expect the same value

#### Scenario: The opposite order
- **WHEN** a row has the two parameters in the opposite order
- **THEN** it expects the same value

#### Scenario: A different name
- **WHEN** the patch has `surname`, and the target has `lastName`
- **THEN** the row with a `@Map` expects the `surname` of the patch, and the row without it expects "refused"

#### Scenario: A null in the patch
- **WHEN** the patch has `null` for a property that can be `null` in the target, and the current object has a value
- **THEN** the row expects `null`
