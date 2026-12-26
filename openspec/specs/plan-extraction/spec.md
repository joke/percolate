# Plan Extraction Spec

## Purpose

This spec defines the selection of the cheapest rule of each goal: the cost of a rule and of a goal, totality dominance (a total rule always beats a partial one, before cost), the report of equal costs as an ambiguity, and the read-only method plan that code generation consumes.

## Requirements

### Requirement: Origin prefers the mapper itself, then the order of uses

The origin of a call SHALL be 0 for a method of the mapper itself and the one-based position in `uses` for a method of a used type. The origin of each other rule SHALL be 0. No strategy SHALL supply or read the origin.

#### Scenario: A strategy does not know the origin
- **WHEN** the rules of the conversion-method strategy for an own method and for a used method are compared
- **THEN** they have the same weight and no other statement of preference

### Requirement: The plan is calculated one time

The processor SHALL extract the plan of a mapper exactly one time, after the expansion and before the first validation of the plan. The validation, the code generation and the debug output SHALL read this plan. If the debug output is off, its stages SHALL NOT calculate anything.

#### Scenario: All stages read one plan
- **WHEN** a mapper passes through all stages after the expansion
- **THEN** each stage reads the same plan object, and only one stage calls the extraction

### Requirement: The cheapest rule of a goal is selected

The cost of a rule SHALL be its own cost and the sum of the costs of its premises. The cost of a goal SHALL be the lowest cost of its rules. A rule with a premise that has no solution SHALL have no cost and SHALL NOT be selected. The plan of a method SHALL contain exactly one rule for each goal that it uses.

#### Scenario: Two chains
- **WHEN** one chain of conversions needs two steps and a different one needs three
- **THEN** the plan contains the chain with two steps

#### Scenario: A premise without a solution
- **WHEN** the cheapest rule of a goal has a premise that no strategy can solve
- **THEN** the plan contains the next rule of this goal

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

### Requirement: Equal costs of two rules are an ambiguity

If two different rules of a goal in the selected plan have the same lowest cost, extraction SHALL report an ambiguity for that goal. It SHALL NOT select by identity, by name, by registration order or by creation order. An equal cost outside the selected plan SHALL have no effect.

#### Scenario: Two conversion methods are equal
- **WHEN** a mapper has `String a(UUID id)` and `String b(UUID id)`, and a `UUID` source feeds a `String` slot
- **THEN** the compilation fails

#### Scenario: The order of the declarations has no effect
- **WHEN** the two methods are declared in the opposite order
- **THEN** the compilation fails with an error that names the same two methods

#### Scenario: An equal cost on a rejected route
- **WHEN** two rules of a goal have equal costs and the plan does not use that goal
- **THEN** no ambiguity is reported

#### Scenario: The selection is repeatable
- **WHEN** the same sources are compiled more than once
- **THEN** each compilation gives the same plan or the same error

#### Scenario: A rule that needs the goal itself
- **WHEN** two goals can use each other without a cost, and only one of them has a different rule
- **THEN** no ambiguity is reported

### Requirement: The plan of least cost does not depend on the reading order

Extraction SHALL find the cheapest plan also if goals can use each other. The order in which it reads goals, premises and rules SHALL NOT have an effect on a cost or on reachability.

#### Scenario: Two goals can use each other
- **WHEN** `A` has a rule without premises with the weight 10 and a rule from `B` with the weight 1, `B` has one rule from `A` with the weight 1, and one rule without a weight needs both
- **THEN** `A` costs 10, `B` costs 11 and the rule costs 21, in each order of its premises

#### Scenario: No rule outside the cycle
- **WHEN** two goals can use each other and neither has a different rule
- **THEN** both are unreachable

### Requirement: The cost has three ordered components

Selection SHALL compare one `Cost` value. Its components SHALL be, in this order: **totality** (fewer partial rules win), **weight** (the lower sum wins), and **origin** (the lower sum wins). At a rule the components add. At a goal the minimum wins. An additional rule SHALL NOT make a plan cheaper in any component. A new preference SHALL be a new component.

#### Scenario: Totality wins over weight
- **WHEN** two rules differ in totality
- **THEN** the rule with fewer partial rules wins, independent of weight

#### Scenario: Weight wins over origin
- **WHEN** a method of the mapper itself needs one more conversion step than a method of a used type
- **THEN** the method of the used type wins

#### Scenario: A rule without a weight
- **WHEN** a rule with the weight 0 is added to a plan
- **THEN** the cost of the plan stays equal or increases

#### Scenario: A declared option does not cause a detour
- **WHEN** a binding declares a `zone`, its source and target have the same type, and a longer route could use the zone
- **THEN** the plan assigns the value directly, and the processor reports that the `zone` has no effect

### Requirement: Cost compares only rules of one case

The engine SHALL compare the cost of rules only within the case that `mapping-structure` selects. A rule of a different case SHALL NOT be selected, and SHALL NOT cause an ambiguity.

#### Scenario: An additional list method
- **WHEN** `List<C> all(List<A>)` is added to a mapper that maps `List<A>` to `List<C>` by element
- **THEN** the compilation reports no ambiguity between `all` and a built-in step
