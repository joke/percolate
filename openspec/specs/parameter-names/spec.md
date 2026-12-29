# parameter-names Specification

## Purpose

Defines when percolate knows the names of the parameters of a method or a constructor, and which error an author gets if a mapping needs a name that a class file does not contain.

## Requirements

### Requirement: A name that the class file does not contain is unknown

Percolate SHALL treat the names of the parameters of a method or constructor as unknown if its class is not a source of the compilation and the compiler gives the names `arg0`, `arg1` and so on in this order. All other names SHALL be known. The arguments of the compiler SHALL NOT matter.

#### Scenario: A source of the compilation
- **WHEN** a class is compiled together with the mapper, and `-parameters` is not set
- **THEN** its names are known

#### Scenario: A compiled constructor with debug information
- **WHEN** a class was compiled with `-g` and without `-parameters`
- **THEN** the names of its constructor are known

#### Scenario: A compiled abstract method
- **WHEN** a mapper inherits an abstract method from an interface that was compiled with `-g` and without `-parameters`
- **THEN** the names of its parameters are unknown

#### Scenario: A compiled record
- **WHEN** a record was compiled without `-g` and without `-parameters`
- **THEN** the names of its components are known

### Requirement: A necessary name that is unknown is an error

If a declaration needs a parameter name that is unknown, the compilation SHALL fail. There SHALL be one error for each method or constructor with unknown names, in place of the errors for each missing name. It SHALL name the method or constructor and its class, state that the class file does not contain the names, and propose to compile that class with `-parameters`.

#### Scenario: A constructor
- **WHEN** a `@Map` names the target `first`, and the class of the target is compiled without names
- **THEN** there is one error, it names the constructor and `-parameters`, and it does not propose `arg0`

#### Scenario: Equal names
- **WHEN** `@MapAll` fills a class that is compiled without names
- **THEN** there is one error that names the constructor and `-parameters`

#### Scenario: An inherited mapper method
- **WHEN** an inherited abstract method declares `source = "person.first"`, and the names of its parameters are unknown
- **THEN** there is one error that names the inherited method and `-parameters`

#### Scenario: A named method
- **WHEN** `using` without a `source` names a method of a used type, and the names of its parameters are unknown
- **THEN** the error names this method and `-parameters`, and proposes `source` if the method has one mapped parameter

### Requirement: Unknown names never connect two methods

Percolate SHALL NOT connect a parameter by an unknown name, neither as an argument of a named method nor as an `@Ambient` value. A key that the author wrote in `@Ambient` SHALL be known.

#### Scenario: Two compiled methods
- **WHEN** the mapper method and the named method are both inherited with unknown names, and `using` has no `source`
- **THEN** the compilation fails, although both have a parameter `arg0`

#### Scenario: Two compiled ambient parameters
- **WHEN** two inherited methods with unknown names have an `@Ambient` parameter without a key at the same position
- **THEN** the compilation fails, and the error proposes `-parameters` or a key

#### Scenario: A written key
- **WHEN** both parameters have `@Ambient("locale")`
- **THEN** the value is supplied

### Requirement: An unknown name that nothing needs is no error

Percolate SHALL NOT report unknown names that no declaration needs. An author SHALL be able to write `arg0` as a target or a source.

#### Scenario: One mapped parameter
- **WHEN** a method of a used type has one mapped parameter with an unknown name, and percolate calls it for a type or with a `source`
- **THEN** the mapper compiles without a message

#### Scenario: A written position
- **WHEN** the author declares `target = "arg0"` and `target = "arg1"` for a compiled class without names
- **THEN** the mapper compiles
