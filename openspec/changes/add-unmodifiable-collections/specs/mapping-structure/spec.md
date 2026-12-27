# Spec Delta

## MODIFIED Requirements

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
