# Spec Delta

## ADDED Requirements

### Requirement: A step can convert a key and a value

The SPI SHALL let a strategy give one step that converts two contents of its source, a key and a value. The code of the strategy SHALL state how a key and a value are read from an entry, and how the converted ones become the result. The engine SHALL contain no syntax of a map.

#### Scenario: The built-in map
- **WHEN** percolate maps a `Map<K, V>` to a `Map<K2, V2>`
- **THEN** the complete code around the two conversions comes from the strategy

#### Scenario: A map of a third party
- **WHEN** a strategy author gives such a step for an own type with keys and values
- **THEN** percolate converts its keys and values without a change of the engine

#### Scenario: Names in nested steps
- **WHEN** the value of a map is a map, and both are mapped entry by entry
- **THEN** each name in the generated code is unique in its method

### Requirement: A step can have a warning

A strategy SHALL be able to give a warning with a step. Percolate SHALL report it only if the step is a part of the plan of a generated method. It SHALL NOT change the selection and SHALL NOT stop the generation. The strategy SHALL get the place of the step, in the words of the author, for the text.

#### Scenario: The step is used
- **WHEN** the plan of a method contains a step with a warning
- **THEN** percolate reports the warning one time and generates the mapper

#### Scenario: The step is not used
- **WHEN** a different step is selected
- **THEN** percolate does not report the warning
