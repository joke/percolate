# explicit-conversion-method Specification

## Purpose

Defines how the author of a mapper names the conversion method for one binding with `@Map(using = "...")`: which methods are candidates, how the source or the parameters with equal names become the arguments, how null, defaults and options apply, and which declarations are errors. It also defines a method that percolate calls only by its name (`@OnlyByName`).

## Requirements

### Requirement: A binding names its conversion method

`@Map` SHALL have an optional member `using` that contains a method name. If it is written, the target SHALL get its value from a call of a method with that name. No other route SHALL supply the value, independent of cost. If the method also declares branches for subtypes, this SHALL apply to each value without a branch. Percolate MAY convert the source before the call and the result after the call.

#### Scenario: A method with equal source and target types
- **WHEN** a binding declares `using = "upper"` and the mapper has `String upper(String s)`
- **THEN** the generated code calls `upper`, although a direct assignment is possible

#### Scenario: One of two equal methods
- **WHEN** `a(UUID)` and `b(UUID)` both return `String`, and the binding declares `using = "b"`
- **THEN** the generated code calls `b`, and no ambiguity is reported

#### Scenario: Conversions around the call
- **WHEN** the source needs a conversion to the parameter type, or the result needs a conversion to the target type
- **THEN** the generated code contains that conversion and the named call

#### Scenario: Other bindings are not affected
- **WHEN** a different binding of the same types has no `using`
- **THEN** the usual selection applies to that binding

#### Scenario: Branches for subtypes
- **WHEN** a method declares a branch for `DogDto` and `@Map(source = "pet", using = "unknown")`
- **THEN** a `DogDto` uses the branch, and each other value goes to `unknown`

### Requirement: All callable methods are candidates by name

The candidates SHALL be all methods with that name that percolate can call: methods of the mapper itself, inherited methods, and methods of used types. `@Ambient` parameters SHALL be supplied as in each other call. If the binding has a `source`, a candidate SHALL have exactly one parameter without `@Ambient`, and the rules for more than one candidate below SHALL apply. If more than one candidate exists, the one with the exact parameter type SHALL win, then the most specific one that fits as in Java. Of two candidates with the same parameter type, the method of the mapper SHALL win over a used type, and an earlier used type over a later one. Candidates that are equally specific and have different parameter types SHALL be an ambiguity. If no candidate accepts the source directly, more than one candidate with a solution SHALL be an ambiguity, independent of cost. A method SHALL NOT be called by itself with its complete source.

#### Scenario: A method of a used type
- **WHEN** a used type has the only method with the name
- **THEN** the generated code calls it on the field of that type

#### Scenario: Overloads
- **WHEN** the mapper has `text(UUID)` and `text(Integer)`, and the source is a `UUID`
- **THEN** the generated code calls `text(UUID)`

#### Scenario: Two methods with the same parameter type
- **WHEN** the mapper and a used type each have `upper(String)`
- **THEN** the generated code calls the method of the mapper

#### Scenario: Unrelated parameter types
- **WHEN** `both(Serializable)` and `both(CharSequence)` accept a `String` source
- **THEN** the compilation fails, and the error names both methods

#### Scenario: A method that cannot be called
- **WHEN** the only method with the name is private, static or not visible to the generated class
- **THEN** the error gives this reason

#### Scenario: A checked exception
- **WHEN** the named method declares a checked exception that the mapper method does not declare
- **THEN** the compilation fails with the error for a checked exception

#### Scenario: Two inherited declarations with a different using
- **WHEN** two supertypes declare the same method with different `using` values
- **THEN** the compilation fails

#### Scenario: An overloaded setter
- **WHEN** the target has `setV(String)` and `setV(Integer)`, and the named method returns `Integer`
- **THEN** the generated code calls `setV(Integer)`

#### Scenario: Overloads of super-types
- **WHEN** the mapper has `text(Number)` and `text(Object)`, and the source is an `Integer`
- **THEN** the generated code calls `text(Number)`

#### Scenario: A primitive source
- **WHEN** the mapper has `f(Object)` and `f(long)`, and the source is an `int`
- **THEN** the generated code calls `f(long)`

#### Scenario: Recursion on the result
- **WHEN** the named method takes the complete source, and its result can only become the target through a second call of the same method
- **THEN** the compilation fails, and the error names the method

#### Scenario: Recursion
- **WHEN** `V map(N n)` has a binding from `n.next` with `using = "map"`
- **THEN** the generated code calls `map` with the next value

#### Scenario: Recursion on the complete parameter
- **WHEN** a binding with the source `n` names the enclosing method in `using`, and the types fit
- **THEN** the compilation fails with the message about an endless call

#### Scenario: Two methods that name each other
- **WHEN** two methods name each other in `using`, and each gives its complete parameter
- **THEN** the compilation fails with one error that names both methods

### Requirement: Null, defaults and options apply to the argument

A `defaultValue`, a `format` and a `zone` of the binding SHALL apply between the source and the argument of the method. If the source can be absent, the parameter does not accept `null` and the target accepts absence, an absent source SHALL give an absent target without a call.

#### Scenario: A default
- **WHEN** the binding declares `using = "upper"` and `defaultValue = "x"`, and the source is `null`
- **THEN** the generated code calls `upper` with `"x"`

#### Scenario: A nullable source and a nullable target
- **WHEN** the source is `null` and the parameter of the method is non-null
- **THEN** the target is `null`, and the method is not called

#### Scenario: A method that accepts null
- **WHEN** the parameter of the method is `@Nullable`
- **THEN** the generated code calls the method also for `null`

#### Scenario: A method whose result can be null
- **WHEN** the named method returns `null` or an empty value, and the target is `@Nullable` or a presence type
- **THEN** the target is absent

#### Scenario: A method whose result can be null and a non-null target
- **WHEN** the named method has a `@Nullable` result, and the target does not accept `null`
- **THEN** the compilation fails, and the error names the result of the method

#### Scenario: A nullable source and a non-null target
- **WHEN** the source is `@Nullable`, the parameter and the target are non-null, and the binding has no default
- **THEN** the compilation fails with the error for a null contradiction

### Requirement: A named list method converts a list

`using` SHALL name a method for the complete value, not for each element. For a different element conversion, the author SHALL declare a method that converts the list.

#### Scenario: A list method
- **WHEN** a binding of a list declares `using = "fullNames"` and the mapper has `List<String> fullNames(List<Person> p)`
- **THEN** the generated code calls `fullNames` with the list of the source and not with a copy

#### Scenario: An element method
- **WHEN** a binding from `List<Person>` to `List<String>` declares `using = "fullName"` and the only method with that name takes a `Person`
- **THEN** the compilation fails, and the error names `fullName`

### Requirement: Incorrect using declarations are errors

The processor SHALL report an error for each of these cases: `using` without a `source` but with a `defaultValue`, a `format` or a `zone`, `using` with a `constant`, an empty name, `using` on a target that also has nested targets, and a name for which no candidate fits. The error SHALL be positioned at the declaration and SHALL name the method.

#### Scenario: The name does not exist
- **WHEN** no callable method has the name
- **THEN** the error states that no method with this name exists, and proposes a similar name if there is one

#### Scenario: The types do not fit
- **WHEN** a method with the name exists, but its parameter or result cannot be connected to the source and the target
- **THEN** the error names the method, its parameter type and its return type

#### Scenario: The number of parameters is incorrect
- **WHEN** the binding has a `source`, and the only method with the name has two parameters without `@Ambient`
- **THEN** the error states that the method must have exactly one mapped parameter, and proposes to remove `source` if each parameter has the name of a parameter of the mapper method

#### Scenario: Using with a constant
- **WHEN** a binding declares `constant` and `using`
- **THEN** the compilation fails

#### Scenario: Using with a nested target
- **WHEN** one binding declares `target = "address"` with `using`, and a different one declares `target = "address.zip"`
- **THEN** the compilation fails

#### Scenario: An option without a source
- **WHEN** a binding declares `using = "label"` and `defaultValue = "x"`, and no `source`
- **THEN** the compilation fails, and the error states that `defaultValue` requires a `source`

### Requirement: Without a source the arguments have the names of the parameters

If a binding declares `using` and no `source`, each parameter of the named method without `@Ambient` SHALL get the parameter of the mapper method with the same name. The position and the type SHALL NOT select a parameter. `@Ambient` parameters of the named method SHALL be supplied as in each other call.

#### Scenario: Two parameters
- **WHEN** `UserProfile map(UserAccount account, UserSettings settings)` declares `@Map(target = "displayName", using = "label")`, and the mapper has `String label(UserAccount account, UserSettings settings)`
- **THEN** the generated code calls `label(account, settings)` for `displayName`

#### Scenario: A different order
- **WHEN** the named method is `label(UserSettings settings, UserAccount account)`
- **THEN** the generated code calls `label(settings, account)`

#### Scenario: Two parameters of the same type
- **WHEN** the mapper method is `map(Person buyer, Person seller)`, and the named method is `label(Person seller, Person buyer)`
- **THEN** the generated code calls `label(seller, buyer)`

#### Scenario: Not all parameters
- **WHEN** the named method has only the parameter `settings`
- **THEN** the generated code calls it with `settings`

#### Scenario: The return value
- **WHEN** `String map(UserAccount account, UserSettings settings)` declares `@Map(using = "label")`
- **THEN** the generated method returns the result of `label(account, settings)`

#### Scenario: A nested target
- **WHEN** a binding declares `target = "header.title"` and `using = "label"`
- **THEN** the arguments are the parameters of the mapper method

#### Scenario: An additional ambient parameter
- **WHEN** the named method is `label(UserAccount account, @Ambient Locale locale)`, and the mapper method has `@Ambient Locale locale`
- **THEN** the generated code calls `label(account, locale)`

#### Scenario: A method of a used type
- **WHEN** a type in `uses` has the only method with the name
- **THEN** the generated code calls it on the field of that type with the arguments by name

### Requirement: Each argument by name is converted on its own

Percolate SHALL convert each argument to the type of its parameter, if necessary, and the result to the target. An argument that Java accepts SHALL be given as it is. If an argument can be `null` and its parameter does not accept this, the compilation SHALL fail with the error for a null contradiction, also if the target accepts absence.

#### Scenario: A conversion of one argument
- **WHEN** the mapper method has `UUID id`, and the named method has `String id` and a second parameter
- **THEN** the generated code converts `id` and gives the second argument as it is

#### Scenario: A list
- **WHEN** both methods have the parameter `List<Item> items`
- **THEN** the named method gets the list of the source and not a copy

#### Scenario: A conversion of the result
- **WHEN** the named method returns `UUID`, and the target is a `String`
- **THEN** the generated code converts the result

#### Scenario: A nullable argument for a nullable parameter
- **WHEN** the parameter `settings` is `@Nullable` in both methods
- **THEN** the generated code calls the method also for `null`

#### Scenario: A nullable argument for a non-null parameter
- **WHEN** `settings` is `@Nullable` only in the mapper method
- **THEN** the compilation fails, and the error names the argument `settings` and the method

#### Scenario: No conversion for one argument
- **WHEN** no conversion exists for the argument `settings`
- **THEN** the error names the target, the argument `settings` and both types

### Requirement: The names decide which overloads are candidates

Without a `source`, each method with the name that percolate can call SHALL be examined: methods of the mapper, inherited methods and methods of used types, also if a container injects them. A method SHALL be a candidate if it has at least one parameter without `@Ambient`, and each of these has the name of a parameter of the mapper method. Candidates that take different sets of parameters SHALL be an ambiguity.

#### Scenario: One overload fits
- **WHEN** the mapper has `label(UserAccount account, UserSettings settings)` and `label(UserAccount account, Theme theme)`, and the mapper method has `account` and `settings`
- **THEN** the generated code calls the first one

#### Scenario: Different sets of parameters
- **WHEN** the mapper has `label(UserAccount account)` and `label(UserAccount account, UserSettings settings)`, and the mapper method has both parameters
- **THEN** the compilation fails, and the error names both methods

#### Scenario: An overload of a used type
- **WHEN** only a used type has an overload whose parameters all have names of the mapper method
- **THEN** the generated code calls it

### Requirement: The types select between overloads as in Java

Of the candidates with the same parameter names, percolate SHALL select as Java does for the declared types of the arguments: first the methods that accept all arguments by subtyping, then those that accept them with boxing, and of these the most specific one. A method is more specific if each of its parameters is a subtype of that of the other method, or the same type, and not all are the same. Parameters SHALL be compared by name. Without a most specific method, the choice SHALL be an ambiguity.

#### Scenario: A more specific overload
- **WHEN** the mapper has `label(Pet pet, Settings settings)` and `label(Duck pet, Settings settings)`, and the mapper method has `Duck pet`
- **THEN** the generated code calls the method for `Duck`

#### Scenario: The declared type is the general one
- **WHEN** the mapper has the same methods, and the mapper method has `Pet pet`
- **THEN** the generated code calls the method for `Pet`, also for a value that is a `Duck`

#### Scenario: A more specific method of a used type
- **WHEN** the mapper has the method for `Pet`, a used type has the method for `Duck`, and the argument is a `Duck`
- **THEN** the generated code calls the method of the used type

#### Scenario: Equal types
- **WHEN** the mapper and a used type have methods with the same parameter types and names
- **THEN** the method of the mapper wins, and of two used types the first one

#### Scenario: No method is the most specific one
- **WHEN** the methods are `label(Duck pet, Object settings)` and `label(Pet pet, Settings settings)`, and both accept the arguments
- **THEN** the compilation fails, and the error names both methods

#### Scenario: A different order of the parameters
- **WHEN** the methods are `label(Settings settings, Pet pet)` and `label(Duck pet, Settings settings)`, and the argument `pet` is a `Duck`
- **THEN** the generated code calls the second one

#### Scenario: Only one overload has a conversion
- **WHEN** no overload accepts the arguments directly, and percolate can convert them for exactly one
- **THEN** the generated code converts the arguments and calls this one

### Requirement: The selected overload decides the type of an overloaded setter

If a setter accepts more than one type, percolate SHALL use the result of the method that `using` selects, with and without a `source`. The other methods with the name SHALL have no effect.

#### Scenario: Overloads with different results
- **WHEN** the mapper has `String map(Pet pet)` and `Integer map(Duck duck)`, the target has `setV(String)` and `setV(Integer)`, and `using = "map"` has a `Duck` as its source
- **THEN** the generated code calls `map` for `Duck` and `setV(Integer)`

#### Scenario: The same by name
- **WHEN** both methods have the parameter name `pet`, the mapper method has `Duck pet`, and `using` has no `source`
- **THEN** the generated code calls `map` for `Duck` and `setV(Integer)`

#### Scenario: An ambient parameter does not count
- **WHEN** a different method with the name accepts the source only at its `@Ambient` parameter
- **THEN** it has no effect on the setter

### Requirement: Only declared branches use the type of the value

The type of a value at run time SHALL NOT select an overload, with and without a `source`. If the called method declares branches for subtypes, these SHALL apply in it.

#### Scenario: A named method with branches
- **WHEN** `using` names the abstract method `toView(Pet pet)` that declares a branch for `Duck`, and a `Pet` that is a `Duck` arrives
- **THEN** the branch for `Duck` applies

#### Scenario: A named method with branches and two parameters
- **WHEN** the abstract method `toView(Pet pet, Settings settings)` declares `@Map(source = "pet", using = "other")` and a branch for `Duck`, and it is called by name
- **THEN** a `Duck` uses the branch, and each other pet goes to `other`

### Requirement: A parameter without an equal name is an error

If no method with the name is a candidate without a `source`, the compilation SHALL fail. The error SHALL name the method, each parameter that has no equal name, and the parameters of the mapper method. It SHALL propose a similar name if there is one.

#### Scenario: A misspelled parameter
- **WHEN** the named method has the parameter `setings`, and the mapper method has `settings`
- **THEN** the error names `setings` and proposes `settings`

#### Scenario: One parameter with a different name
- **WHEN** `map(Person person)` declares `@Map(target = "label", using = "label")`, and the only method is `label(Person p)`
- **THEN** the error names `p`, and proposes `source = "person"`

#### Scenario: No mapped parameter
- **WHEN** the only method with the name has no parameter without `@Ambient`
- **THEN** the error states that the method needs a mapped parameter

### Requirement: A call by name never calls its own method

A method SHALL NOT be named by its own binding without a `source`, because it would get the same arguments again. Generated methods that call each other in this way SHALL be an error too.

#### Scenario: The method itself
- **WHEN** `String map(A a, B b)` declares `@Map(using = "map")`
- **THEN** the compilation fails with the message about an endless call

#### Scenario: Two methods
- **WHEN** two abstract methods with the parameters `a` and `b` name each other in `using` without a `source`
- **THEN** the compilation fails with one error that names both methods

### Requirement: Branches for subtypes need one source

A method with branches for subtypes SHALL NOT use `using` without a `source` for its return value, because the branches read one value.

#### Scenario: A branch and a call by name
- **WHEN** a method declares a branch for `DogDto` and `@Map(using = "unknown")`
- **THEN** the compilation fails, and the error proposes to add a `source`

### Requirement: A method can be called only by its name

An author SHALL be able to put `@OnlyByName` on a method of the mapper or of a used type. Percolate SHALL then never select this method because of its types: not for a pair, not as a step of a chain, not as a method that fits, and not for an element. The method SHALL exclude no conversion and SHALL be no part of an ambiguity. A `using` with its name SHALL call it as each other method. Percolate SHALL still generate the body of an abstract method with it.

#### Scenario: Not found by its types
- **WHEN** a mapper has `@OnlyByName default String shortId(UUID id)`, and a `UUID` feeds a `String` without a `using`
- **THEN** the generated code uses the built-in conversion

#### Scenario: Named with using
- **WHEN** a binding of the same mapper has `using = "shortId"`
- **THEN** the generated code calls `shortId`

#### Scenario: Two methods for one pair
- **WHEN** a mapper has `C one(A a)` and `@OnlyByName C two(A a)`, and an `A` feeds a `C`
- **THEN** the generated code calls `one`, without an ambiguity

#### Scenario: A method of a used type
- **WHEN** a method of a used type has the annotation
- **THEN** it is not found by its types, also if the type is in a different module

#### Scenario: A method that percolate generates
- **WHEN** an abstract method `C summary(A a)` has the annotation, and a different method maps a `List<A>` to a `List<C>`
- **THEN** percolate generates `summary`, and the elements do not use it

#### Scenario: The first method of a reverse
- **WHEN** the abstract method `C map(A a)` has the annotation, and `@Reverse A back(C c)` is in the mapper
- **THEN** percolate takes the declarations from `map`

#### Scenario: Two inherited declarations
- **WHEN** two supertypes declare the same method, and only one of them has the annotation
- **THEN** the compilation fails as for a different `@Map`

### Requirement: A call by name needs one name for each parameter

If a type inherits one method from two super-types, and a parameter without an inherited value has different names in the declarations, a binding with `using` and without `source` SHALL NOT call this method. The error SHALL name the method, the declaring types and the type that inherits the method, and SHALL tell the author to declare the method in this type. A different overload with the name SHALL stay a candidate. Each other call of the method SHALL work, because it does not use the names.

#### Scenario: The names are exchanged
- **WHEN** a used type inherits `Box box(String width, String height)` and `Box box(String height, String width)`, and `map(String width, String height)` declares `using = "box"` without a `source`
- **THEN** the compilation fails for both orders of the names of the interfaces, and the error names `box` and the used type

#### Scenario: Only one declaration has the names of the mapper method
- **WHEN** one interface declares `box(String width, String height)`, the other one declares `box(String x, String y)`, and the same mapper method calls `box` by name
- **THEN** the compilation fails for both orders of the names of the interfaces with the same error

#### Scenario: A call with a source
- **WHEN** a used type inherits `Box box(String a)` and `Box box(String b)`, and a binding declares `source` and `using = "box"`
- **THEN** the mapper compiles

#### Scenario: A call because of the types
- **WHEN** a used type inherits `Box box(String a)` and `Box box(String b)`, and a `String` feeds a `Box` without `using`
- **THEN** the mapper compiles

#### Scenario: A class and an interface
- **WHEN** a mapper extends a class with a body for `box(String width, String height)`, implements an interface with `box(String height, String width)`, and calls `box` by name
- **THEN** the compilation fails for both orders of the names, and the error tells the author to declare the method in the mapper
