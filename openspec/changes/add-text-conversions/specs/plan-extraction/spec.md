# Spec Delta

## MODIFIED Requirements

### Requirement: A total rule wins over a partial rule

Totality SHALL be the most significant component of the `Cost` vector. A rule whose subtree contains fewer partial rules SHALL win, independent of weight. A partial rule can throw for a valid input, and the author of its strategy selected this risk. Of the built-in rules, the conversions from a text (see `text-conversion`) and of a `double` or a `float` to a `BigDecimal` SHALL be partial. A conversion that the author declared, for example with a `format`, SHALL NOT be partial. The count SHALL include premises and lambda contents. A rule that handles `null` or an empty `Optional` SHALL NOT be partial.

#### Scenario: A total rule beats a lighter partial one
- **WHEN** a goal has a total rule and a partial rule with a lower weight
- **THEN** extraction selects the total rule

#### Scenario: A partial rule is the only rule
- **WHEN** a goal has one rule, which a strategy of a third party marks as partial
- **THEN** extraction selects the partial rule

#### Scenario: A method beside a conversion from a text
- **WHEN** a `String` feeds a `Money` through `Money of(int cents)`, and also through the two methods `Name name(String s)` and `Money price(Name n)`
- **THEN** extraction selects the two methods, because the other route parses the text
