# Spec Delta

## ADDED Requirements

### Requirement: A return value without a source is a specific error

If a return value has no directive, no declared children and no implicit source, and no plan exists, the error SHALL state that the source of the return value is not declared. It SHALL name each parameter that the author can use and SHALL show `@Map(source = "…")` as the solution. The generic "no plan" message SHALL NOT replace it. The error SHALL be positioned at the method.

#### Scenario: Two mapped parameters
- **WHEN** a mapper declares `String text(UUID id, String other)` without a directive
- **THEN** the error is at `text`, names `id` and `other`, and shows `@Map(source = "id")`

#### Scenario: A container with two mapped parameters
- **WHEN** a mapper declares `List<String> list(List<String> a, List<String> b)` without a directive
- **THEN** the error names `a` and `b`, and it does not name an intermediate type such as `Stream`

#### Scenario: Only an ambient parameter
- **WHEN** a mapper declares `String text(@Ambient String prefix)` without a directive
- **THEN** the error states that the return value has no source and names `prefix`

#### Scenario: A constant return value
- **WHEN** a method with two mapped parameters declares `@Map(constant = "x")`
- **THEN** the compilation succeeds

### Requirement: The self-call error names the missing conversion

If a method has no plan because only a call of itself has the correct types, the error SHALL name the type of the source and the type of the return value, and SHALL state that a conversion between them is missing. It SHALL name only the source of the return value, and not the other parameters.

#### Scenario: A scalar conversion is missing
- **WHEN** a mapper declares `String text(UUID id, @Ambient Locale locale)` and no conversion exists
- **THEN** the error states that a conversion from `UUID` to `String` is missing, and it does not name `Locale`

#### Scenario: An element conversion is missing
- **WHEN** a mapper declares a method from `List<A>` to `List<B>` and no conversion from `A` to `B` exists
- **THEN** the error also names a conversion of the element type as a solution
