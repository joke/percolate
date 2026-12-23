# Spec Delta

## ADDED Requirements

### Requirement: An @Ambient parameter is a source only by name

An `@Ambient` parameter SHALL be a source only if a declared source path starts with it, or if a method asks for it with its own `@Ambient` parameter. It SHALL NOT be the implicit source of a return value, and it SHALL NOT be counted when the implicit source is found (see `graph-expansion`). A `BY_TYPE` port SHALL NOT bind it by its type.

#### Scenario: An ambient parameter roots a source path

- **WHEN** a mapper declares

  ```java
  @Map(target = "address",  source = "customer.address")
  @Map(target = "orderRef", source = "order.id")
  OrderView map(Customer customer, @Ambient Order order);
  ```

- **THEN** `orderRef` is produced by descending `order.getId()`
- **AND** `order` is simultaneously published as an ambient binding under key `"order"`

#### Scenario: The source validation accepts an ambient parameter

- **WHEN** a `@Map` source's first segment names an `@Ambient` parameter
- **THEN** the directive is accepted, with no ambient-specific exclusion

#### Scenario: An ambient parameter has the type of the return value

- **WHEN** a mapper declares `String text(UUID id, @Ambient String prefix)` without a directive
- **THEN** the generated method never returns `prefix`

#### Scenario: A method has only an ambient parameter

- **WHEN** a mapper declares `String text(@Ambient String prefix)` without a directive
- **THEN** the compilation fails, because the return value has no source

#### Scenario: A named ambient parameter is the return value

- **WHEN** a mapper declares `@Map(source = "prefix") String text(UUID id, @Ambient String prefix)`
- **THEN** the generated method returns `prefix`

#### Scenario: An ambient parameter is not matched by type in an element scope

- **WHEN** a `BY_TYPE` port in a child (element) scope matches the type of an enclosing method's ambient parameter
- **THEN** it does not bind it

### Requirement: Each access to an @Ambient parameter uses its one declaration

A parameter is declared one time. Thus a declared source path and a request by name SHALL each materialise a `Value` at the location of that declaration, in the scope that requests it. In one scope, both SHALL give the identical `Value`. A `Dep` edge SHALL NOT cross a scope boundary.

#### Scenario: Both access paths resolve to the declaration's one location

- **WHEN** the parameter is reached once by name from a child scope and once by a source path in its own scope
- **THEN** each materialises a `Value` at that declaration's location, in its own requesting scope

## REMOVED Requirements

### Requirement: An @Ambient parameter remains an ordinary @Map source
**Reason**: It required that a return value can use an ambient parameter because of its type. That was a mistake: the purpose of the annotation is to give context to methods that ask for it.
**Migration**: See "An @Ambient parameter is a source only by name". To return an ambient parameter, name it with `@Map(source = "…")`.
