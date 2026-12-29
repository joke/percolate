# Spec Delta

## ADDED Requirements

### Requirement: Percolate describes the parameters of a method

For each method that can be called, percolate SHALL give a strategy the parameters in the order of their declaration: the name, the type with its nullness, and the name of the inherited value that the parameter takes, if a reader declared one. A strategy SHALL NOT need to read an annotation of a parameter.

#### Scenario: A method with an ambient parameter
- **WHEN** a strategy gets the method `Price price(Integer factor, @Ambient("o") Order order)`
- **THEN** the parameter `factor` has no name of an inherited value, and `order` has `o`

#### Scenario: A method of a used type
- **WHEN** the method belongs to a type in `uses`
- **THEN** the strategy gets the same description

## MODIFIED Requirements

### Requirement: The seam gives the text forms

`ResolveCtx` SHALL give the one form for the text of a type, or none. If more than one form is for the type, percolate SHALL refuse the mapping itself, and the strategy SHALL NOT see the forms. A strategy of a third party SHALL be able to get the literal of a type through it. The processor SHALL load the forms one time through the `ServiceLoader`, in a fixed order.

#### Scenario: A strategy with a literal of its own
- **WHEN** a strategy of a third party reads the text of its own annotation for an `int` target
- **THEN** it gets the literal from the form for `int`, without a class of the built-in strategies

#### Scenario: A type without a form
- **WHEN** a strategy asks for the form of a type that has none
- **THEN** it gets an empty answer

#### Scenario: Two forms
- **WHEN** a strategy of a third party asks for the form of a type that has two
- **THEN** percolate names both forms in its error, and the strategy contains no code for it
