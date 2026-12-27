# subtype-mapping Specification

## Purpose

Defines how the author of a mapper declares different mappings for the subtypes of a source with `@MapSubtype`: what a branch does, which branch applies, when a value without a branch is an error, and which code is generated.

## Requirements

### Requirement: A method declares branches for subtypes

`@MapSubtype` SHALL be a repeatable annotation of a mapper method with the mandatory class members `source` and `target`. Each one declares a branch: a source value of the type `source` SHALL be mapped to the type `target`. The branches SHALL apply to the value that is the source of the return value.

#### Scenario: Two subtypes
- **WHEN** `Pet map(PetDto pet)` declares the branches `DogDto` to `Dog` and `CatDto` to `Cat`, and the mapper has a method for each pair
- **THEN** a `DogDto` gives the `Dog` of its method, and a `CatDto` gives the `Cat` of its method

#### Scenario: An element of a list
- **WHEN** the same mapper declares `List<Pet> all(List<PetDto> pets)`
- **THEN** each element is mapped by the branch for its subtype

#### Scenario: A source path
- **WHEN** a method declares `@Map(source = "owner.pet", using = "unknown")` and branches for the subtypes of `PetDto`
- **THEN** the branches apply to the pet of the owner

#### Scenario: More than one possible source
- **WHEN** a method with two mapped parameters declares branches and no source for its return value
- **THEN** the compilation fails, and the error says that the branches need one source

### Requirement: A branch is a usual mapping

Percolate SHALL map the source type of a branch to its target type with the same rules as each other pair of types. `@Map` and options of the method SHALL NOT apply to a branch. `@Ambient` values of the method SHALL be available in it.

#### Scenario: A generated method for the pair
- **WHEN** the mapper declares `Dog dog(DogDto dog)` with its own `@Map` lines
- **THEN** the branch calls `dog`

#### Scenario: A method of a used type
- **WHEN** only a used type has a method from `DogDto` to `Dog`
- **THEN** the branch calls it

#### Scenario: An ambient value
- **WHEN** the method for the pair has an `@Ambient` parameter, and the method with the branches supplies it
- **THEN** the branch passes the value on

#### Scenario: No mapping for one branch
- **WHEN** nothing converts `DogDto` to `Dog`
- **THEN** the compilation fails, and the error names both types and proposes the signature of a method

#### Scenario: No mapping for two branches
- **WHEN** nothing converts the pairs of two branches
- **THEN** one compilation reports both pairs

### Requirement: Declared branches come first

If a source is present, percolate SHALL ask the branches before each other rule for the return value.

#### Scenario: Equal types
- **WHEN** `Animal copy(Animal animal)` declares a branch from `Dog` to `Puppy` and `@Map(source = "animal")`, and the mapper has `Puppy puppy(Dog dog)`
- **THEN** a `Dog` goes to `puppy`, and each other animal is used as it is

#### Scenario: A different method for the same pair
- **WHEN** a used type also has a method from `PetDto` to `Pet`
- **THEN** the generated method uses its branches and not this method

### Requirement: The most specific branch applies

If the source type of one branch is a subtype of that of a different branch, the subtype SHALL be tested first, independent of the order of the declarations. For unrelated types, the order of the declarations SHALL decide.

#### Scenario: A subtype is declared last
- **WHEN** the branches are `DogDto` to `Dog` and then `PuppyDto` to `Puppy`, and `PuppyDto` extends `DogDto`
- **THEN** a `PuppyDto` gives a `Puppy`

#### Scenario: A subtype without a branch
- **WHEN** only `DogDto` has a branch, and a `PuppyDto` arrives
- **THEN** the branch of `DogDto` applies

#### Scenario: Two interfaces
- **WHEN** the branches are for the unrelated interfaces `Swims` and `Flies`, in this order, and a value implements both
- **THEN** the branch of `Swims` applies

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

### Requirement: A sealed source is complete with all its subtypes

A sealed type that cannot have an object of its own SHALL be covered if each subtype that it permits is covered. A type SHALL be covered if a branch has it or a supertype of it as its source. If the source is covered, the method SHALL NOT need a declaration for other values. If a sealed source is not covered, the error SHALL name each subtype that is missing.

#### Scenario: All subtypes
- **WHEN** the sealed interface `PetDto` permits `DogDto` and `CatDto`, and both have a branch
- **THEN** the mapper compiles without an "otherwise"

#### Scenario: One subtype is missing
- **WHEN** `PetDto` also permits `BirdDto`, which has no branch
- **THEN** the compilation fails, and the error names `BirdDto`

#### Scenario: A sealed type below a sealed type
- **WHEN** `PetDto` permits the sealed interface `BirdDto`, and only the two subtypes of `BirdDto` have a branch
- **THEN** `BirdDto` is covered

#### Scenario: A sealed class that is not abstract
- **WHEN** `PetDto` is a sealed class that is not abstract, and each permitted subtype has a branch
- **THEN** the compilation fails without an "otherwise", because a `PetDto` itself can arrive

#### Scenario: A source level without sealed types
- **WHEN** a mapper is compiled with `--release 11`, and `PetDto` is in a library for Java 17
- **THEN** percolate handles `PetDto` as a type that is not sealed

### Requirement: An unnecessary otherwise is an error

If the branches cover each value of the source, a declaration for other values SHALL be an error, because it has no effect.

#### Scenario: A sealed source with a named method
- **WHEN** the branches cover the sealed type `PetDto`, and the method also declares `@Map(source = "pet", using = "unknown")`
- **THEN** the compilation fails, and the error says that no value reaches the declaration

#### Scenario: Only the source is declared
- **WHEN** the branches cover the sealed type of the value at `owner.pet`, and the method declares `@Map(source = "owner.pet")` without `using`
- **THEN** the mapper compiles, because the declaration says which value the branches read

### Requirement: Absence is decided before the branches

If the source can be `null` or is an `Optional`, percolate SHALL apply the rules for absence first, and the branches only to a present value.

#### Scenario: A null source
- **WHEN** `@Nullable Pet map(@Nullable PetDto pet)` declares branches and gets `null`
- **THEN** the result is `null`

#### Scenario: A target that is never null
- **WHEN** `Pet map(@Nullable PetDto pet)` declares branches
- **THEN** the compilation fails as for each other mapping of a value that can be `null`

#### Scenario: A nullable result of a branch
- **WHEN** the method for a pair has a `@Nullable` result, and the target of the method with the branches is not `@Nullable`
- **THEN** the compilation fails

### Requirement: A wrong branch is an error

The source type of a branch SHALL be a real subtype of the source, and its target type SHALL be the target or a subtype of it. Both SHALL be classes or interfaces without type parameters that the generated class can use. Each source type SHALL occur one time. A violation SHALL be an error that names the type and the reason.

#### Scenario: Not a subtype of the source
- **WHEN** a branch of `Pet map(PetDto pet)` has the source `CarDto`
- **THEN** the compilation fails, and the error names `CarDto` and `PetDto`

#### Scenario: The source itself
- **WHEN** a branch of `Pet map(PetDto pet)` has the source `PetDto`
- **THEN** the compilation fails, and the error proposes the declaration for values without a branch

#### Scenario: Not a subtype of the target
- **WHEN** a branch of `Pet map(PetDto pet)` has the target `Car`
- **THEN** the compilation fails, and the error names `Car` and `Pet`

#### Scenario: The same source two times
- **WHEN** two branches have the source `DogDto`
- **THEN** the compilation fails

#### Scenario: A generic class
- **WHEN** a branch has the source `Box.class`, and `Box` has a type parameter
- **THEN** the compilation fails, and the error says that a generic class cannot be a branch

#### Scenario: The target of the method
- **WHEN** a branch maps `DogDto` to `Pet`, and the mapper has `default Pet dog(DogDto dog)`
- **THEN** the branch calls `dog`

#### Scenario: A container method
- **WHEN** `List<Pet> all(List<PetDto> pets)` declares a branch for `DogDto`
- **THEN** the compilation fails, and the error proposes a method for one element

### Requirement: The source level selects the generated form

The generated code SHALL compile at the source level of the mapper. From Java 21 it SHALL be a `switch` over the types, from Java 16 an `instanceof` with a variable, and before that an `instanceof` with a cast. `percolate.switch.style=classic` SHALL prevent the `switch`. `arrow` SHALL select the `switch` only from Java 21, and SHALL NOT be an error before that.

#### Scenario: Java 21
- **WHEN** a mapper with a covered sealed source is compiled with `--release 21`
- **THEN** the generated method is a `switch` over the types without a `default`

#### Scenario: Java 21 with an otherwise
- **WHEN** the source is not sealed, and the method declares an "otherwise"
- **THEN** the `default` of the `switch` contains it

#### Scenario: Java 17
- **WHEN** the same mapper is compiled with `--release 17`
- **THEN** the generated method tests each branch with `instanceof` and a variable, and percolate still checks that the sealed source is covered

#### Scenario: Java 11
- **WHEN** a mapper with branches is compiled with `--release 11`
- **THEN** the generated code compiles, and uses `instanceof` with a cast

#### Scenario: Classic style
- **WHEN** `percolate.switch.style` is `classic` and the source level is Java 21
- **THEN** the generated method uses `instanceof`

#### Scenario: Arrow style for an older level
- **WHEN** `percolate.switch.style` is `arrow` and the source level is Java 17
- **THEN** the generated method uses `instanceof`, and the mapper compiles

### Requirement: An unknown subtype at runtime fails

If a sealed source was covered when the mapper was compiled, and a subtype that was added later arrives, the generated code SHALL throw an exception. It SHALL NOT return `null` or the result of a different branch.

#### Scenario: The mapper is older than the subtype
- **WHEN** `BirdDto` is added to a sealed type, and the mapper is not compiled again
- **THEN** a `BirdDto` gives an exception
