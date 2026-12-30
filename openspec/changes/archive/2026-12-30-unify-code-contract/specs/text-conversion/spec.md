# Spec Delta

## MODIFIED Requirements

### Requirement: One form describes the text of a type

The SPI SHALL have a role that describes the text of one type. A form SHALL state which types it is for, how a text in a declaration becomes a value, and optionally how a value becomes a text and how a text becomes a value at runtime. A direction SHALL be code that exists or not, and percolate SHALL decide from this alone if it offers the conversion. Percolate SHALL discover the forms on the processor path. The engine SHALL NOT know a type that has a form.

#### Scenario: A form of a third party
- **WHEN** a module on the processor path has a form for `Money` with all answers
- **THEN** percolate converts `String` to `Money` and `Money` to `String`, and accepts `constant = "5 EUR"` for a `Money`

#### Scenario: A form with one direction
- **WHEN** a form gives a value for a text in a declaration and a conversion to a text, but no conversion from a text
- **THEN** a `Money` feeds a `String`, and a `String` for a `Money` fails to compile

#### Scenario: No built-in form
- **WHEN** the built-in strategies and forms are not on the processor path
- **THEN** percolate has no conversion for a text
