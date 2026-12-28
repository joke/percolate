# failure-report Specification

## Purpose

Defines what an error of the search tells the author: a code, the chain from the result of the method to the gap, the routes that stopped there, the corrections and the locations, so that a person and an AI agent can find the cause.

## Requirements

### Requirement: Each error of the search has a code

An error of a missing plan or of an ambiguity SHALL start with a stable code in brackets. Each kind SHALL have its own code. The manual SHALL list the codes.

#### Scenario: A missing conversion
- **WHEN** no route converts a `String` to `Money`
- **THEN** the error starts with the code of a missing conversion

### Requirement: The first line is complete

The first line of an error SHALL name the code, the method, what is wrong and the place of the gap. Each later line SHALL start with `| ` and a label, so that it stays readable if an IDE joins the lines.

#### Scenario: A nested target
- **WHEN** the gap is at `order.total.amount`
- **THEN** the first line names the method, both types and `order.total.amount`

#### Scenario: A reason in a nested target
- **WHEN** a constant cannot be converted to the type of the target `order.count`
- **THEN** the first line names the reason and `order.count`

### Requirement: The error shows the chain to the gap

The error SHALL show each place from the result of the method to the gap, each with its type and the way it is built. The chain SHALL end at the first goal where no single route leads further. If one route alone needs several places there, the error SHALL show the chain to each of them, and its first line SHALL name each gap.

#### Scenario: A nested gap
- **WHEN** a constructor parameter of a nested object has no conversion
- **THEN** the error shows the method result, the object and the parameter, in this order

#### Scenario: One route that needs two places
- **WHEN** one constructor needs two parameters and neither has a conversion
- **THEN** there is one error, its first line names both, and it shows the chain to each

#### Scenario: Two routes with a gap
- **WHEN** two routes of one goal could be completed
- **THEN** the chain ends at this goal, and the error shows both routes, whatever their order

### Requirement: The error shows the routes that the author can use

The error SHALL show a route of the last goal if the route has a refusal, calls a method of the author, has at least one value that the source already gives, needs only values without a plan that are places of their own, or has a correction. The error SHALL only count the other routes. The order of the routes SHALL be the same in each compilation.

#### Scenario: A method of the author with an unreachable parameter
- **WHEN** a method of the mapper returns the target type and its parameter cannot be made
- **THEN** the error shows this method and the missing parameter

#### Scenario: A route into parts
- **WHEN** a constructor needs a parameter that nothing converts, and the source gives none of its values yet
- **THEN** the constructor leads to the gap, and the chain shows the parameter

#### Scenario: Routes that cannot start
- **WHEN** four routes have no value from the source and no correction
- **THEN** the error says that four other routes stopped, and does not list them

#### Scenario: A correction
- **WHEN** one added method would complete the mapping
- **THEN** the error shows the signature of this method

### Requirement: A place of its own is what the author can name

A value SHALL be a place of its own if it is a member, an element, the content of a presence type, a branch or the value for the other cases, if it is a part of a declared source path, or if its target has declared parts. An intermediate value of a conversion SHALL be no place.

#### Scenario: An intermediate value
- **WHEN** a route needs only a value that a conversion would make on the way to the target, and no value of the source is given to it
- **THEN** the route is counted and not listed

### Requirement: The error names each location

The error SHALL name in its text each location that it uses: the declaration of the method, the annotation, and each property or parameter of the chain, with the qualified name of its class. The text SHALL be complete without the notes.

#### Scenario: A class of a dependency
- **WHEN** a location is in a class from a jar
- **THEN** the error names the class and the member

#### Scenario: Notes are off
- **WHEN** the compilation runs with `-nowarn`
- **THEN** the error still names each location

### Requirement: A location in a source has a note

The processor SHALL add a note for each different element of the chain and of the shown routes that is in a source of the compilation. One error SHALL have at most eight notes, the nearest to the gap first. A note SHALL name the code of its error.

#### Scenario: A source property
- **WHEN** the source property of the gap is in a source file
- **THEN** a note stands at its declaration

#### Scenario: Many locations
- **WHEN** an error has twelve locations
- **THEN** it has eight notes, and its text names all twelve
