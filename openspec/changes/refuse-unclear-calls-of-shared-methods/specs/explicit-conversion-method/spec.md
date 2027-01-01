# Spec Delta

## ADDED Requirements

### Requirement: A call by name needs one name for each parameter

If a type inherits one method from two super-types, and a parameter without an inherited value has different names in the declarations, a binding with `using` and without `source` SHALL NOT call this method. The error SHALL name the method, the declaring types and the type that inherits the method, and SHALL tell the author to declare the method in this type. A different overload with the name SHALL stay a candidate. Each other call of the method SHALL work, because it does not use the names.

#### Scenario: The names are exchanged
- **WHEN** a used type inherits `Box box(String width, String height)` and `Box box(String height, String width)`, and `map(String width, String height)` declares `using = "box"` without a `source`
- **THEN** the compilation fails for both orders of the names of the interfaces, and the error names `box` and the used type

#### Scenario: Only one declaration has the names of the mapper method
- **WHEN** one interface declares `box(String width, String height)`, the other one declares `box(String x, String y)`, and the same mapper method calls `box` by name
- **THEN** the compilation fails for both orders of the names of the interfaces with the same error

#### Scenario: A call with a source
- **WHEN** a used type inherits `Box box(String a)` and `Box box(String b)`, and a binding declares `source` and `using = "box"`
- **THEN** the mapper compiles

#### Scenario: A call because of the types
- **WHEN** a used type inherits `Box box(String a)` and `Box box(String b)`, and a `String` feeds a `Box` without `using`
- **THEN** the mapper compiles

#### Scenario: A class and an interface
- **WHEN** a mapper extends a class with a body for `box(String width, String height)`, implements an interface with `box(String height, String width)`, and calls `box` by name
- **THEN** the compilation fails for both orders of the names, and the error tells the author to declare the method in the mapper
