# Spec Delta

## MODIFIED Requirements

### Requirement: A value without a branch needs a declaration

If a value can arrive that no branch covers, the method SHALL declare what happens with it: with `@Map` or `@Ignore` for the parts of the target, or with a `@Map` for the return value itself. These declarations SHALL then apply only to values without a branch. A `defaultValue` or a `constant` for the return value SHALL be an error on a method with branches. If the method has none, the compilation SHALL fail. Percolate SHALL NOT select a rule for such a value itself.

#### Scenario: A concrete target
- **WHEN** a method from `Animal` to `AnimalView` declares a branch for `Dog` and a `@Map` for each property of `AnimalView`
- **THEN** a `Dog` uses the branch, and each other animal gives an `AnimalView` from the `@Map` lines

#### Scenario: A method of the author
- **WHEN** a method declares branches and `@Map(source = "pet", using = "unknown")`
- **THEN** a value without a branch goes to `unknown`

#### Scenario: A default or a constant for the return value
- **WHEN** a method declares branches and `defaultValue` or `constant` for its return value
- **THEN** the compilation fails, and the error says that they cannot be used with `@MapSubtype`

#### Scenario: Nothing is declared
- **WHEN** `PetDto` is an interface that is not sealed, and the method declares only branches
- **THEN** the compilation fails, and the error proposes a `@Map` with `using`

#### Scenario: Another rule could convert it
- **WHEN** `Animal copy(Animal animal)` declares only a branch for `Dog`
- **THEN** the compilation fails, although an `Animal` could be used as it is

#### Scenario: A level is no declaration
- **WHEN** a method from `Animal` to `AnimalView` declares only branches and `@Unmapped(target = IGNORE)`
- **THEN** the compilation fails as without the `@Unmapped`
