# Spec Delta

## MODIFIED Requirements

### Requirement: Generated class shape

For every `@Mapper`-annotated interface (or abstract class) `<Name>` for which `GenerateStage` emits code, the generated `JavaFile` SHALL contain a single top-level type with the following shape:

- **Package**: the same package as the `@Mapper`-annotated type.
- **Class name**: `<Name>Impl` where `<Name>` is the simple name of the `@Mapper`-annotated type. For a nested type, `<Name>` contains the simple names of its outer types, separated by `_`.
- **Visibility**: `public`.
- **Modifier**: `final` **iff** the `-Apercolate.classes.final` compiler option is `true`; absent by default. (Default changed: previously the class was unconditionally `final`.)
- **Annotations**: `@javax.annotation.processing.Generated("io.github.joke.percolate")`, followed by the class annotations of the selected component model (see the `component-models` capability). With the `default` model, `@Generated` is the only annotation.
- **Supertype clause**: `implements <Name>` (or `extends <Name>` if the `@Mapper` is an abstract class — slice-1 fixtures use interfaces).
- **Constructor**: a mapper without used types has exactly one `public` constructor, with an empty parameter list and an empty body. A mapper with used types has one `public` constructor with one parameter for each used type, in the order of `uses`, that assigns each parameter to its field. With the `default` component model, such a mapper also has a `public` constructor without parameters (see the `component-models` capability). A constructor carries the constructor annotations of the selected component model, and no other annotation. Its parameters are `final` iff `-Apercolate.parameters.final` is `true`.
- **Methods**: one `@Override`-annotated `public` method per abstract method discovered in the source `<Name>`, with the same signature (return type, parameter types and names, and varargs) as the abstract method, additionally `final` iff `-Apercolate.methods.final` is `true`, and with each parameter additionally `final` iff `-Apercolate.parameters.final` is `true`.

The class SHALL declare no nested types. It SHALL declare one `private final` instance field for each used type, and no other instance field. It MAY declare `private static final` fields **only** as strategy-requested hoisted members (see the member-hoisting requirement). The name of a used-type field SHALL NOT conflict with the name of a hoisted member. A mapper without used types whose strategies request no members SHALL declare no fields. Imports SHALL be managed by JavaPoet — no fully-qualified class references SHALL appear in the rendered source for any type that can be imported.

#### Scenario: Generated class for a trivial mapper with no finality options set

- **WHEN** the processor runs against an interface `package com.example; @Mapper public interface PersonMapper { Human map(Person person); }` whose graph is fully realised, with none of `percolate.classes.final`, `percolate.methods.final`, `percolate.parameters.final`, `percolate.component.model` set
- **THEN** the `Filer` receives a `JavaFile` whose package is `com.example` and whose top-level type is `PersonMapperImpl`
- **AND** the type is declared `public class PersonMapperImpl implements PersonMapper` (no `final` on the class)
- **AND** the type carries exactly the annotation `@Generated("io.github.joke.percolate")` (resolved to `javax.annotation.processing.Generated`)
- **AND** the type declares one public no-arg constructor with an empty body
- **AND** the type declares one method `@Override public Human map(Person person)` (no `final` on the method, no `final` on the parameter)
- **AND** the type declares no fields (no strategy requested a member)

#### Scenario: Imports are managed by JavaPoet

- **WHEN** the rendered source of a generated `<Name>Impl` is inspected
- **THEN** no `import` line declares a class from the same package as the generated type
- **AND** every reference to a class outside `java.lang` resolves through an `import` line or through a `ClassName`/`TypeName` JavaPoet construct
- **AND** no rendered source line contains the substring `java.lang.` (the JavaPoet-managed default import covers it)

#### Scenario: percolate.classes.final renders a final class

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.classes.final=true`
- **THEN** the generated type is declared `public final class PersonMapperImpl implements PersonMapper`

#### Scenario: percolate.methods.final renders final methods

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.methods.final=true`
- **THEN** the generated method is declared `@Override public final Human map(Person person)`

#### Scenario: percolate.parameters.final renders final parameters

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.parameters.final=true`
- **THEN** the generated method's parameter is declared `final Person person`

#### Scenario: The three finality switches compose independently

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.classes.final=true` and `-Apercolate.methods.final=true` but `-Apercolate.parameters.final` unset
- **THEN** the generated class is `final`, the generated method is `final`, and its parameter carries no `final` modifier

#### Scenario: A component model annotates the class and the constructor

- **WHEN** the processor runs against `PersonMapper` with `-Apercolate.component.model=jakarta`
- **THEN** the generated type carries `@Generated("io.github.joke.percolate")` followed by `@Singleton`
- **AND** its one public no-arg constructor carries `@Inject`
- **AND** the methods and fields are the same as without the option

#### Scenario: A used type gives a field and a constructor parameter

- **WHEN** the processor runs against `@Mapper(uses = CustomerMapper.class) interface OrderMapper` with `-Apercolate.component.model=jakarta`
- **THEN** the generated type declares the field `private final CustomerMapper customerMapper`
- **AND** its only constructor is `public`, has the parameter `CustomerMapper customerMapper`, and assigns it to the field

#### Scenario: Two used types have the same simple name

- **WHEN** a mapper uses `a.CustomerMapper` and `b.CustomerMapper`
- **THEN** the two fields have different names, and the generated class compiles

#### Scenario: Two nested mappers with one name

- **WHEN** `O1.In` and `O2.In` are `@Mapper` types of one package
- **THEN** the types `O1_InImpl` and `O2_InImpl` are generated

#### Scenario: A class name that is taken
- **WHEN** a nested mapper `Outer.Inner` and a type `Outer_InnerImpl` are in one package
- **THEN** the compilation fails, and the error states how the name of the class is made

#### Scenario: Varargs
- **WHEN** a mapper declares `List<String> map(String... a)`
- **THEN** the generated method has the parameter `String... a`

## ADDED Requirements

### Requirement: The modifiers of generated members are options

The generate stage SHALL render the modifiers of every strategy-requested class member according to two independent compile-time processor options, both advertised by `getSupportedOptions()`:

- `percolate.helpers.visibility` — the member's access modifier. Accepted values are `private` (the default), `package`, `protected` and `public`. The value `package` emits no access modifier.
- `percolate.helpers.static` — when `true` (the default), each member is declared `static`.

The two options SHALL compose and SHALL apply to both member kinds. A requested **field** SHALL additionally always be `final`, which is not configurable, because a mutable shared field would change behaviour rather than style.

The defaults SHALL reproduce the previous unconditional `private static final` field exactly, so no existing generated output changes.

An unknown value SHALL be an error, as for each other option with a fixed list of values.

Neither option SHALL change **which** members are emitted, their dedup identity, their order, or their allocated names — only the modifiers. The style SHALL be invisible to strategies: a strategy declares a member request and references the member by dedup key, and cannot observe the modifiers the stage applied.

#### Scenario: Default style reproduces the previous output
- **WHEN** neither option is set
- **THEN** a requested field renders as `private static final DateTimeFormatter <name> = …;`
- **AND** a requested method renders as `private static <returnType> <name>(…)`

#### Scenario: Visibility is configurable
- **WHEN** `percolate.helpers.visibility=protected` is set
- **THEN** a requested method renders as `protected static <returnType> <name>(…)`

#### Scenario: Package visibility emits no access modifier
- **WHEN** `percolate.helpers.visibility=package` is set
- **THEN** a requested method declares no access modifier

#### Scenario: static is configurable
- **WHEN** `percolate.helpers.static=false` is set
- **THEN** a requested method renders without `static`
- **AND** a requested field renders as `private final …`

#### Scenario: The two options compose
- **WHEN** `percolate.helpers.visibility=public` and `percolate.helpers.static=false` are both set
- **THEN** a requested method renders as `public <returnType> <name>(…)`

#### Scenario: An unknown visibility is an error
- **WHEN** `-Apercolate.helpers.visibility=wombat` is set
- **THEN** the compilation fails, and the error names the option, the value and the permitted values

#### Scenario: The style does not change member selection
- **WHEN** the same mapper is generated under differing values of both options
- **THEN** the emitted members, their count, their dedup identity and their allocated names are the same in every case

## REMOVED Requirements

### Requirement: Generated member modifiers are configurable
**Reason**: An unknown value is an error.
**Migration**: Correct the value of the option.

### Requirement: A checked exception is declared or refused

A method with a checked exception SHALL be called only directly in the body of a generated method that declares the exception. A plan that calls it in a lambda, or in a method that does not declare the exception, SHALL be a compile error that names the method and the exception. Percolate SHALL NOT take another method with a higher cost instead.

#### Scenario: A declared exception at the root
- **WHEN** `String map(Integer a) throws IOException` uses `String conv(Integer a) throws IOException`
- **THEN** the generated code compiles

#### Scenario: A call in a lambda
- **WHEN** `List<String> map(List<Integer> a) throws IOException` would call `conv` for each element
- **THEN** the compilation fails and says that a lambda cannot throw the exception
