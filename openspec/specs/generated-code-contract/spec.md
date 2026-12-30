# generated-code-contract Specification

## Purpose

The contract between an extension and percolate for generated code: what the code of an extension can ask for, which form it states, how percolate makes an expression of the declared type from it, and which mistakes percolate reports.

## Requirements

### Requirement: There is one contract for generated code

The code of a rule, of a read, of an operation of a container and of a direction of a text form SHALL have one common interface. Each code SHALL be able to ask for the value of a premise, the body of a premise, a free name, a requested member of the generated class, the declaration of a local variable, and the source version. What a code can ask for SHALL NOT depend on the kind of its rule.

#### Scenario: A free name in a mapping with a lambda
- **WHEN** a mapper declares `Mono<Set<String>> map(Flux<Integer> collected)`
- **THEN** the generated code compiles, and no variable in it hides the parameter `collected`

#### Scenario: A rule for each element
- **WHEN** a strategy gives a rule of the kind `EACH` with the source and one premise for each element, and its code uses the lambda of this premise
- **THEN** the mapper compiles, and the strategy selects no special interface for this rule

#### Scenario: The source version
- **WHEN** the code of an operation of a container asks for the source version
- **THEN** it gets the version for which the generated class is compiled

### Requirement: The code of a step reads each premise by its name

A code SHALL get the value of a premise by the name of the premise. If a rule has exactly one value, or exactly one body, the code SHALL be able to get it without a name. The order of the premises SHALL have no effect on the code. A value or a body that a code asks for two times SHALL give the same text.

#### Scenario: Two values
- **WHEN** a rule has the premises `first` and `last`, and its code asks for `last`
- **THEN** it gets the value of `last`

#### Scenario: A name that does not exist
- **WHEN** a code asks for the value `lasst`, and its rule has the premises `first` and `last`
- **THEN** the compilation fails with an error that names the extension, the step, `lasst`, and the two premises

#### Scenario: More than one value without a name
- **WHEN** a code asks for its only value, and its rule has two
- **THEN** the compilation fails with an error that names the extension, the step and the two premises

### Requirement: A code can use a body in two ways

A premise for each element, for a present value, for a branch, or for a source without a branch SHALL have a body. A code SHALL be able to use this body as a complete lambda, or as the local variables and the value apart. The code SHALL be able to state how the variable of the body is read, for example as the key of an entry.

A body SHALL say if it gives its variable back unchanged and with the same Java type, so that a code can leave out a call that has no effect.

#### Scenario: A complete lambda
- **WHEN** the conversion of an element needs local variables
- **THEN** the lambda that the code gets has a block, and the code of the extension is the same as for one expression

#### Scenario: A body with a local variable in a switch
- **WHEN** a branch needs a local variable, and the code of the rule is a `switch` expression
- **THEN** the code can write a block that ends with `yield`

#### Scenario: The key of an entry
- **WHEN** a code states that the variable of the body `key` is read as `entry.getKey()`
- **THEN** the conversion of the key reads this expression

#### Scenario: Elements that stay as they are
- **WHEN** a `List<Integer>` feeds a `Set<Integer>`
- **THEN** the generated code contains no call of `map`

#### Scenario: Elements with a different Java type
- **WHEN** a `List<Integer>` feeds a `Set<Number>`
- **THEN** the body does not say that it gives its variable back unchanged

### Requirement: A name in generated code is free

Each name that percolate gives to a code SHALL be different from each parameter, local variable and lambda parameter that is visible at that place. This SHALL also apply to the code of a helper method. A code SHALL be able to ask for a name by a text or by a type.

#### Scenario: A nested step
- **WHEN** a code asks for the name `entry`, and the value of the entry is mapped with the same code
- **THEN** the two names are different

#### Scenario: A helper method
- **WHEN** a code that gives statements stands below the return value, and asks for the name `source`
- **THEN** the generated class compiles

### Requirement: A code states its form

A code SHALL be one of: an expression that has the target type at each place, an expression whose type the compiler finds only from its place, or the statements of a complete method body that returns the value. A code that states no form SHALL have the first one. Percolate SHALL read the form only from the code, and SHALL NOT derive it from the type of the target.

#### Scenario: An own conversion with statements
- **WHEN** a conversion of a third party gives statements for the return value of a method
- **THEN** they are the body of this method, without a `return` around them

#### Scenario: Statements where an expression is necessary
- **WHEN** the same conversion is an argument of a constructor
- **THEN** percolate generates a helper method with the statements, and calls it

#### Scenario: Statements for each element
- **WHEN** the same conversion applies to each element of a list
- **THEN** the statements are the block of the lambda

### Requirement: An expression gets its declared type

If the compiler finds the type of an expression only from its place, and the place gives no type, percolate SHALL add a cast to the declared type. This SHALL apply equally to a built-in container and to one of a third party. Percolate SHALL NOT add a cast to an expression that has the declared type.

#### Scenario: An own container in a nested mapping
- **WHEN** a container `Box` of a third party is created as `new BoxImpl<>(value)`, states that its type is found from the place, and a mapper declares `Mono<Optional<Box<String>>> map(Mono<String> value)`
- **THEN** the generated code compiles

#### Scenario: A built-in list in a nested mapping
- **WHEN** a mapper declares `List<Optional<List<String>>> map(List<String> source)`
- **THEN** the generated code compiles

#### Scenario: No cast without a need
- **WHEN** a mapper with modifiable and unmodifiable lists, sets and maps inside of an `Optional` is compiled with `-Xlint:cast` and `-Werror`
- **THEN** the compilation passes

### Requirement: Code can use the result of other code as its value

An extension SHALL be able to apply one code to the result of a different one, such as the end of a sequence to its mapped elements. The result SHALL have the form of the code that is applied last. The premises SHALL stay available to both.

#### Scenario: A sequence with its own end
- **WHEN** a strategy applies the code that ends an own sequence to the mapped elements, and that code states that its type is found from the place
- **THEN** the complete expression has this form too

### Requirement: The renderer names no type of a container

The part of the processor that renders code SHALL contain no name of a container, a collection or a map, and SHALL NOT ask if a type is a list or a set.

#### Scenario: The rendering code is examined
- **WHEN** the classes that render a step are inspected
- **THEN** they contain no qualified name of a collection or a map
