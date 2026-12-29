# Spec Delta

## MODIFIED Requirements

### Requirement: An @Ambient parameter is a source only by name

An `@Ambient` parameter SHALL be a source only if a declared source path starts with it, if a method asks for it with its own `@Ambient` parameter, or if a method that `using` names without a `source` has a parameter with its name. It SHALL NOT be the implicit source of a return value, and it SHALL NOT be counted when the implicit source is found (see `graph-expansion`). It SHALL NOT be bound by its type.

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

- **WHEN** an element goal has the type of an enclosing method's ambient parameter
- **THEN** it does not bind it

#### Scenario: A named method has a parameter with the name
- **WHEN** `map(Customer customer, @Ambient Order order)` declares `@Map(target = "label", using = "label")`, and the mapper has `label(Customer customer, Order order)` without `@Ambient`
- **THEN** the generated code calls `label(customer, order)`

#### Scenario: An ambient parameter with a key of its own
- **WHEN** the parameter is `@Ambient("currency") String code`, and the named method has a parameter `code` without `@Ambient`
- **THEN** the argument is `code`, because a source has the name of the parameter and not the key
