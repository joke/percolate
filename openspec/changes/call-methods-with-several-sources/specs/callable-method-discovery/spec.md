# Spec Delta

## ADDED Requirements

### Requirement: The index has methods with any number of parameters

The index of callable methods SHALL contain a method independent of the number of its parameters. The index SHALL NOT read `@Ambient`.

#### Scenario: Two mapped parameters
- **WHEN** the mapper declares `default Pet adopt(Dog d, Owner o)`
- **THEN** a binding with `using = "adopt"` finds the method

### Requirement: Only one mapped parameter permits an automatic call

Without `using`, percolate SHALL call a method only if it has exactly one parameter without `@Ambient`.

#### Scenario: Two mapped parameters
- **WHEN** the mapper declares `default Pet adopt(Dog d, Owner o)`, and a binding without `using` needs a `Pet` from a `Dog`
- **THEN** percolate does not call `adopt`

#### Scenario: One mapped and one ambient parameter
- **WHEN** the mapper declares `default Price mapPrice(Integer factor, @Ambient Order order)`, and a binding needs a `Price` from an `Integer`
- **THEN** percolate can call `mapPrice`

#### Scenario: Only ambient parameters
- **WHEN** the mapper declares `default Price mapPrice(@Ambient Order order)`
- **THEN** percolate does not call it

## REMOVED Requirements

### Requirement: Multi-parameter methods are filtered
**Reason**: The index does not filter by the number of parameters; the strategy for method calls does. The requirement also excluded a call with several mapped parameters, which `using` without a `source` now permits.
**Migration**: None. A method with several mapped parameters is still never called without `using`.
