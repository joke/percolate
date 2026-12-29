# Proposal

## Why

A target value often needs more than one parameter of the mapper method, for example a display name from an account and its settings. A method that `using` names can have only one parameter without `@Ambient`, so today the author must make a parameter `@Ambient` in both methods, although it is a normal source.

Such a call connects parameters by their names. The names of a compiled class are not always in its class file. Percolate then uses `arg0`, `arg1`, and its errors do not say why. Two such methods could even be connected by position without an error.

## What Changes

- `using` without a `source` calls the method with the parameters of the mapper method. Each parameter without `@Ambient` gets the parameter with the same name:

  ```java
  @Map(target = "language", source = "settings.language")
  @Map(target = "displayName", using = "localizedDisplayName")
  UserProfile map(UserAccount account, UserSettings settings);

  default String localizedDisplayName(UserAccount account, UserSettings settings) { … }
  ```

- Names select the source, and types only select the conversion. This is the rule for constructors. Percolate converts each argument if necessary.
- Overloads are resolved as for `using` with a `source` and for automatic conversion methods: own, inherited and used methods are examined, and the most specific one for the declared types wins, as in Java. A `Duck` goes to `label(Duck pet, …)`, and a `Pet` goes to `label(Pet pet, …)`.
- A value that is a `Duck` only at run time goes to the method for `Pet`. `@MapSubtype` on that method selects by the value, as today.
- One component selects between overloads. Today this rule exists three times, and a fourth place only approximates it: a mapper with `map(Pet)`, `map(Duck)` and an overloaded setter does not compile, although `map(Duck)` is the clear choice. This is corrected for `using` with a `source` too.
- A parameter without an equal name is a compile error that proposes a similar name.
- `using` with a `source` does not change: the method has exactly one mapped parameter.
- Percolate still never selects a method with several mapped parameters without `using`.
- If percolate needs a parameter name that the class file does not contain, the compilation fails with one error for the method or constructor. The error names it and proposes `-parameters`.
- An `@Ambient` key that comes from such an unknown name is an error. It was accepted before if both sides had the same `argN`. **BREAKING** for this rare case.

Not in this change:

- A list of sources, such as `source = {"person.first", "person.last"}`. The author can give the complete object.
- A general warning if a class is compiled without `-parameters`. Many classes do not need the argument, and percolate cannot see the arguments of the compiler.
- An expression language in the annotation.
- `using` for a method without a mapped parameter.
- More than one mapped parameter for the method of a `@MapSubtype` branch.

## Capabilities

### New Capabilities

- `parameter-names`: when percolate knows the name of a parameter, and what it reports if a necessary name is unknown.

### Modified Capabilities

- `explicit-conversion-method`: `using` without a `source`, the assignment by name, the selection of an overload, and the errors.
- `callable-method-discovery`: the index contains methods with any number of parameters; the former rejection of several mapped parameters is withdrawn.
- `ambient-parameters`: an `@Ambient` parameter of the mapper method is also a source if a named method has a parameter with its name.
- `directive-reading`: a reader can declare a named method without a source.
- `expansion-strategy-spi`: a goal says that its named method gets the parameters by name, and a premise asks for one of them.
- `unmapped-properties`: a parameter that a named method gets by name is read.
- `user-manual`: the new form of `using`, and the names of compiled classes.

## Impact

- `annotations`: only the Javadoc of `Map.using`. The type of `source` does not change.
- `spi`: one new method of `Goal` with a default, and one new kind of `Premise`. Both are additions. A strategy with a `switch` over all kinds of premises must handle the new one.
- `processor`: one component for the selection between methods, the search, the plan, the check of unread sources, the errors.
- `strategies-builtin`: the reader of `@Map` and the strategy for method calls.
