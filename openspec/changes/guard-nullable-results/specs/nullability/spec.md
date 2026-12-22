# Spec Delta

## ADDED Requirements

### Requirement: The crossing applies to produced values

The crossing from `NULLABLE` to `NON_NULL` SHALL apply to the result of an operation in the same way as to a source value. A non-null slot, a non-null mapper return value and a primitive slot SHALL each get the guard.

#### Scenario: A nullable conversion result feeds a non-null slot
- **WHEN** a conversion method returns `@Nullable B` and feeds a non-null slot, and no default is declared
- **THEN** the generated code guards the call with `requireNonNull` and names the slot

#### Scenario: A nullable conversion result is the mapper return value
- **WHEN** a conversion method returns `@Nullable B` and produces a non-null mapper return value
- **THEN** the generated code guards the call with `requireNonNull`

#### Scenario: A nullable conversion result feeds a nullable slot
- **WHEN** a conversion method returns `@Nullable B` and feeds a `@Nullable` slot
- **THEN** the generated code contains no guard

#### Scenario: A used mapper returns a nullable result
- **WHEN** a method of a used mapper returns `@Nullable B` and feeds a non-null slot
- **THEN** the generated code guards the call with `requireNonNull`

#### Scenario: A non-null method wins
- **WHEN** a method with a non-null result and a method with a `@Nullable` result can both feed a non-null slot without a default
- **THEN** the generated code calls the method with the non-null result, in each declaration order
