# equal-name-mapping Specification

## Purpose

Defines how an author maps all properties with equal names in one declaration, which declaration wins for a property, how duplicates between several sources are resolved, and which declarations are errors.

## Requirements

### Requirement: One declaration supplies all properties with equal names

`@MapAll` SHALL supply each open property of its target from the property with the same name of its source. A property SHALL be open if it is no extra of the form, and no `@Map`, `@Ignore` or more exact `@MapAll` names it or a part of it. The names SHALL be equal, including their case. The result SHALL be the same as with one `@Map` for each supplied property, written after the other declarations in the order of the properties of the class.

#### Scenario: Equal names
- **WHEN** `Person` and `Human` both have `name` and `age`, and `@MapAll(source = "person") Human map(Person person)` is declared
- **THEN** the generated code is the same as with a `@Map` for `name` and a `@Map` for `age`

#### Scenario: A conversion
- **WHEN** `age` is an `int` in the source and a `Long` in the target
- **THEN** the value is converted as with a `@Map` for `age`

#### Scenario: Each form of construction
- **WHEN** the target is a record, a class with a builder, a class with a constructor and setters, or a bean
- **THEN** `@MapAll` supplies its open properties

#### Scenario: A name with a different case
- **WHEN** the source has `userName`, and the target has `username`
- **THEN** the compilation fails, and the error proposes `userName`

#### Scenario: A property with two accessors
- **WHEN** the source has `getName()` and `name()`
- **THEN** this is one source for `name`, and the accessor is selected as for a `@Map`

#### Scenario: An extra of a builder
- **WHEN** a builder has the extra method `tag(String)`, and the source has a property `tag`
- **THEN** `@MapAll` does not supply `tag`

### Requirement: A property without a supply stays an error

A property that no `@Map` or `@MapAll` supplies and no `@Ignore` names SHALL be reported with the level of the target (see `unmapped-properties`), which is an error by default. The message SHALL name each such property. If a property of a declared source has a similar name, or if a parameter has the name of the property, the message SHALL propose it.

#### Scenario: The target gets a new property that the source does not have
- **WHEN** a method has a `@MapAll`, and `version` is added to the target only
- **THEN** the compilation fails, and the error names `version`

#### Scenario: The target gets a new property that the source has
- **WHEN** `email` is added to a target, and the source of the `@MapAll` has `email`
- **THEN** the mapper compiles and supplies `email`

#### Scenario: A parameter that is the value
- **WHEN** `@MapAll(source = "person") Human map(Person person, String nickname)` is declared, and only the target has a property `nickname`
- **THEN** the compilation fails, and the error proposes `@Map(target = "nickname", source = "nickname")`

#### Scenario: Equal names without a conversion
- **WHEN** both classes have `color`, and no conversion between the two types exists
- **THEN** the compilation fails as with a `@Map` for `color`, and the error names the source and the target

### Requirement: A more exact declaration wins

A `@Map` or an `@Ignore` for a property or for a part of it SHALL win over a `@MapAll` for the object that has the property. A `@MapAll` with the property as its target SHALL win in the same way.

#### Scenario: A different source for one property
- **WHEN** a method declares `@MapAll(source = "person")` and `@Map(target = "name", source = "person.nickname")`
- **THEN** `name` gets the nickname, and the other properties get the values with their names

#### Scenario: A property that is left out
- **WHEN** a method declares `@MapAll(source = "person")` and `@Ignore(target = "version")`, and both classes have `version`
- **THEN** the generated code does not set `version`

#### Scenario: A part of a property
- **WHEN** a method declares `@MapAll(source = "person")` and `@Map(target = "address.zip", source = "person.zip")`, and the address also has a `city`
- **THEN** `@MapAll` supplies neither `address` nor `address.city`, and the error names `address.city`

#### Scenario: A nested target with its own source
- **WHEN** a method declares `@MapAll(source = "customer")` and `@MapAll(target = "address", source = "address")`, and the customer has a property `address` too
- **THEN** the address is built from the parameter `address`, and this is no duplicate

### Requirement: Two sources for one property are an error

If more than one `@MapAll` for the same target can supply an open property, the compilation SHALL fail. Percolate SHALL NOT select a source by the order of the declarations or parameters, by a type, or by an existing conversion. One error SHALL name all such properties of the target with all their sources, and SHALL propose a `@Map`. If none of these `@MapAll` has an `over`, the error SHALL also name the member `over`.

#### Scenario: Two parameters
- **WHEN** a method declares `@MapAll(source = "customer")` and `@MapAll(source = "address")`, and both sources and the target have `id`
- **THEN** the compilation fails, and the error names `customer.id` and `address.id`

#### Scenario: Two paths of one parameter
- **WHEN** a method declares `@MapAll(source = "order")` and `@MapAll(source = "order.customer")`, and both sources and the target have `id`
- **THEN** the compilation fails, and the error names `order.id` and `order.customer.id`

#### Scenario: Only one type fits
- **WHEN** both sources have `id`, and only one of them can be converted to the type of the target
- **THEN** the compilation fails

#### Scenario: A source gets a new property
- **WHEN** only `address` has `city`, and `city` is then added to `Customer`
- **THEN** the compilation fails, and the source of `city` does not change without a decision of the author

#### Scenario: The author decides
- **WHEN** both sources have `id`, and the method also declares `@Map(target = "id", source = "customer.id")` or `@Ignore(target = "id")`
- **THEN** `id` is no duplicate

#### Scenario: The target does not have the property
- **WHEN** both sources have `createdAt`, and the target does not
- **THEN** the mapper compiles

#### Scenario: More than one duplicate
- **WHEN** both sources and the target have `id` and `version`
- **THEN** one error names both properties, and no other error says that they have no supply

#### Scenario: A patch and a current object without a declared winner
- **WHEN** a method declares `@MapAll(source = "current")` and `@MapAll(source = "patch")`, and both have `lastName`
- **THEN** the compilation fails, and the error names `over`

#### Scenario: A third source beside an over
- **WHEN** a method declares `@MapAll(source = "patch", over = "current")` and `@MapAll(source = "defaults")`, and `current` and `defaults` have `status`, which the patch does not have
- **THEN** the compilation fails, and the error names `current.status` and `defaults.status`

### Requirement: The source is a path or the only mapped parameter

The `source` of `@MapAll` SHALL be a path with the rules of the `source` of a `@Map`. Without it, the implicit source of the method SHALL be used. If the method has no implicit source, the compilation SHALL fail, and the error SHALL name the parameters. An `@Ambient` parameter SHALL be a source only if the path names it.

#### Scenario: One parameter
- **WHEN** `@MapAll Human map(Person person, @Ambient Locale locale)` is declared
- **THEN** the properties of `person` are used

#### Scenario: Two parameters without a source
- **WHEN** `@MapAll OrderView map(Customer customer, Address address)` is declared
- **THEN** the compilation fails, and the error names `customer` and `address`

#### Scenario: A path that does not exist
- **WHEN** a method declares `@MapAll(source = "person.adress")`, and `Person` has `address`
- **THEN** the compilation fails with the error of a `@Map` for this path, and the error proposes `person.address`

#### Scenario: A source that can be absent
- **WHEN** `person.address` is `@Nullable`, and a method declares `@MapAll(target = "address", source = "person.address")`
- **THEN** each value from it can be absent, as with a `@Map` for each property

### Requirement: One level is filled

`@MapAll` SHALL supply only the properties of the object at its target. A nested object SHALL be converted as with a `@Map` for its property, or SHALL have its own `@MapAll`. A target or a source that is a sequence SHALL be an error that proposes a method for one element.

#### Scenario: A nested object with a method
- **WHEN** both classes have `address`, and the mapper has a method from `Address` to `AddressView`
- **THEN** the generated code calls this method

#### Scenario: A nested object without a method
- **WHEN** both classes have `address` with different types, and no conversion exists
- **THEN** the compilation fails, although the two address classes have equal names

#### Scenario: Several objects become one
- **WHEN** a method declares `@MapAll(source = "order")` and `@MapAll(source = "order.customer")`, and no open property is in both
- **THEN** the target gets the properties of both objects

#### Scenario: A list
- **WHEN** a method that returns `List<Human>` declares `@MapAll`
- **THEN** the compilation fails, and the error proposes a method for one element

### Requirement: A declaration without an effect or with a contradiction is an error

A `@MapAll` that supplies no property and takes part in no duplicate SHALL be an error. Two `@MapAll` with the same target and the same source, and a `@MapAll` beside a `@Map` for the same target, SHALL be errors. This error SHALL NOT appear in addition to a different error for the same declaration.

#### Scenario: No equal name
- **WHEN** the source of a `@MapAll` has no property with the name of an open property
- **THEN** the compilation fails, and the error says that the `@MapAll` has no effect

#### Scenario: Each property is declared
- **WHEN** each property of the target has a `@Map` or is named in `@Ignore`, and the method also declares a `@MapAll`
- **THEN** the compilation fails

#### Scenario: The same declaration two times
- **WHEN** a method with the parameter `person` declares `@MapAll` and `@MapAll(source = "person")`
- **THEN** the compilation fails with one error, and no property is reported as a duplicate

#### Scenario: A target that already has a source
- **WHEN** a method declares `@Map(target = "address", source = "person.address")` and `@MapAll(target = "address", source = "person.home")`
- **THEN** the compilation fails, and the error names `address`

### Requirement: Other declarations of the method treat it as a group of bindings

`@MapAll` SHALL follow the rules for `@Map` lines where a method has branches for subtypes, where a method has a body, and where two inherited declarations of one method are compared.

#### Scenario: Branches
- **WHEN** a method declares a branch for `Dog` and a `@MapAll`
- **THEN** the `@MapAll` applies only to a value without a branch

#### Scenario: A sealed source with all branches
- **WHEN** the branches cover each value of the source, and the method declares a `@MapAll`
- **THEN** the compilation fails, because no value reaches the declaration

#### Scenario: A method with a body
- **WHEN** a `default` method of the mapper has a `@MapAll`
- **THEN** the compilation fails with the error for mapping annotations without an effect

#### Scenario: Two inherited declarations
- **WHEN** two supertypes declare the same method, and only one of them has a `@MapAll`
- **THEN** the compilation fails

### Requirement: One object is laid over a second one

A `@MapAll` with an `over` SHALL supply each open property from the object at `source` if this object has a property with the same name, else from the object at `over`. Only the names SHALL decide, when the mapper is compiled. A value, a type or an existing conversion SHALL NOT select the object. The result SHALL be the same as with one `@Map` for each supplied property.

#### Scenario: The names overlap
- **WHEN** `Customer` has `id`, `version`, `firstName` and `lastName`, `CustomerPatch` has `firstName` and `lastName`, and `@MapAll(source = "patch", over = "current") Customer apply(Customer current, CustomerPatch patch)` is declared
- **THEN** the result has the names of the patch, and the `id` and the `version` of the current object

#### Scenario: A null in the patch
- **WHEN** `lastName` can be `null` in the patch and in the target, and the patch has `null`
- **THEN** the target gets `null`, and not the value of the current object

#### Scenario: A null that the target does not accept
- **WHEN** `lastName` is `@Nullable` in the patch only
- **THEN** the compilation fails as with a `@Map` from `patch.lastName`

#### Scenario: A type without a conversion
- **WHEN** both objects have `birthday`, and no conversion from the type in the patch to the type of the target exists
- **THEN** the compilation fails, although the value of the current object fits

#### Scenario: A property that only the patch has
- **WHEN** the target and the patch have `email`, and the current object does not
- **THEN** the target gets the value of the patch

#### Scenario: A property that neither has
- **WHEN** the target has `country`, and neither the patch nor the current object has it
- **THEN** the compilation fails, and the error names `country`

#### Scenario: A nested target
- **WHEN** a method declares `@MapAll(source = "current")` and `@MapAll(target = "address", source = "patch", over = "current.address")`, and only the current address has `country`
- **THEN** the result has a new address with the values of the patch and the current `country`

#### Scenario: A list
- **WHEN** both objects have `tags`, and the target is an `@Unmodifiable List<String>`
- **THEN** the target gets the complete list of the patch with the rules of `collection-modifiability`, and no element of the current list

### Requirement: An explicit declaration wins over both objects

A `@Map`, an `@Ignore` or a more exact `@MapAll` SHALL win over a `@MapAll` with an `over` in the same way as over one without it.

#### Scenario: A different name in the patch
- **WHEN** a method also declares `@Map(target = "lastName", source = "patch.surname")`
- **THEN** `lastName` gets the `surname` of the patch, and the mapper compiles without a message

#### Scenario: The current version stays
- **WHEN** both objects have `version`, and the method also declares `@Map(target = "version", source = "current.version")` and `@Ignore(source = "patch.version")`
- **THEN** the result has the `version` of the current object

#### Scenario: A part of a nested object
- **WHEN** the patch has `city`, and the method also declares `@MapAll(target = "address", source = "current.address")` and `@Map(target = "address.city", source = "patch.city")`
- **THEN** the result has the current address with the city of the patch

#### Scenario: An ignored target
- **WHEN** the method also declares `@Ignore(target = "version")` for a property that the class can be created without
- **THEN** the default of the class stays, and not the value of the current object

### Requirement: A property that cannot be read is not replaced

If the class of the object at `source` has a member for an open property, but the generated class cannot use it, and the object at `over` has the property, the compilation SHALL fail. The error SHALL name the path and the reason. An explicit declaration for the property SHALL resolve it.

#### Scenario: A field without an accessor
- **WHEN** `CustomerPatch` has the private field `lastName` without an accessor, and the current object has a readable `lastName`
- **THEN** the compilation fails, and the error names `patch.lastName`

#### Scenario: An accessor from a later annotation processor
- **WHEN** a different annotation processor adds the accessor of `lastName` to the patch after percolate has read the class
- **THEN** percolate waits for the next round, and the target gets the value of the patch

#### Scenario: A property that the patch does not have
- **WHEN** `CustomerPatch` has no member for `version`
- **THEN** the target gets the value of the current object without a message

### Requirement: The second object is a path

The `over` of `@MapAll` SHALL be a path with the rules of its `source`. An `over` that is written as the empty text SHALL be an error. Without a `source`, the object that is laid over SHALL be the implicit source of the method.

#### Scenario: A path that does not exist
- **WHEN** a method declares `over = "curent"`, and it has the parameter `current`
- **THEN** the compilation fails, and the error proposes `current`

#### Scenario: A sequence
- **WHEN** `over` names a `List<Customer>`
- **THEN** the compilation fails, and the error says that `@MapAll` reads the properties of one object

#### Scenario: An empty text
- **WHEN** a method declares `@MapAll(source = "patch", over = "")`
- **THEN** the compilation fails

#### Scenario: An ambient parameter
- **WHEN** `@MapAll(over = "current") Customer apply(@Ambient Customer current, CustomerPatch patch)` is declared
- **THEN** `patch` is laid over `current`

### Requirement: A second object without an effect is an error

If no open property comes from the object at `over`, and it takes part in no duplicate, the compilation SHALL fail. This error SHALL NOT appear in addition to a different error for the same declaration. A `@MapAll` whose object at `source` supplies no property SHALL stay an error, also if the object at `over` supplies one.

#### Scenario: The patch supplies all
- **WHEN** the patch has each property of the target
- **THEN** the compilation fails, and the error says that `over` has no effect

#### Scenario: The same path two times
- **WHEN** a method declares `@MapAll(source = "patch", over = "patch")`
- **THEN** the compilation fails, and the error says that `over` has no effect

#### Scenario: The patch supplies nothing
- **WHEN** the patch has no property with the name of an open property
- **THEN** the compilation fails, and the error says that the `@MapAll` from `patch` has no effect
