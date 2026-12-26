# Design

## Context

`binding-tree` reads the properties of sources and targets at one place. The accessors, the forms of construction and the index of conversion methods still ask javac directly. Methods of generic super-types of a mapper are resolved correctly already; `ResolvedMethod` is the model for this change.

`binding-tree` added three places that the query replaces too: `Setters` (the `set` methods of a class), `BuilderAssembly` (the methods of a builder, also an inherited one that returns its self type, and the static factory) and `ExtraMethods` (the fields and accessors that decide whether a builder method is a property). `CompileResolveCtx.membersOf` defers a mapper if a supertype does not exist yet; the new query must keep this.

## Goals / Non-Goals

**Goals:**
- One answer to "which members can I use, and which types do they have".

**Non-Goals:**
- Generic mapper methods (`<X> List<X> f(List<X>)`). They get a clear error in `remaining-fixes`.
- Wildcards as a source or a target.
- New naming conventions for accessors and setters.

## Decisions

### D1. One query with resolved types

`ResolveCtx` gives the constructors, methods and fields of a `TypeUse`. Each one has its types and nullness after the replacement of type variables (`Types.asMemberOf`), and a javac element only for the position of an error. A strategy cannot forget the replacement, because it never sees the declared type.

```mermaid
flowchart LR
    U["type use: Box&lt;A&gt;"] --> Q[members]
    Q --> F1[accessible from the generated class?]
    F1 --> F2[replace type variables]
    F2 --> R["getValue(): A"]
    R --> A[accessors]
    R --> C[construction]
    R --> N[names and proposals]
```

### D2. Accessible from the generated class

The generated class is in the package of the mapper. It extends the mapper only if the mapper is a class. The rule is the one of Java: public, or not private in the same package. A protected member of a class in a different package is not accessible. The class of the member must be accessible, too.

### D3. A member that is not accessible is still named

If a name exists but is not accessible, the error says so. "Does not exist" would be wrong and does not help.

### D4. More than one setter

All setters of a property are candidates. The structure rule selects the one with the type of the source, then the one that fits as in Java. Two equal candidates are an ambiguity. This is the present rule for more than one accessor.

## Risks / Trade-offs

- [The replacement loses nullness annotations of type arguments, because javac drops them in some calls] → `TypeUse` carries them. Task 1.2 tests a `Box<@Nullable A>`.
- [A raw type has no type arguments] → Its members keep their bound, and a type variable without an argument is refused with a reason.

## Corrections during the implementation

The plan was written before `conversion-goals`, `structure-by-type` and `binding-tree`.

- Members are read by the query only, also in `Setters`, `BuilderAssembly`, `ExtraMethods`, the accessors and `EnumConversion`. A `Member` carries the type variables that it declares itself (`typeVariables`), for the static factory of a generic builder.
- `CompileResolveCtx.membersOf` is gone. `ResolveCtx` has `members(TypeUse)` (usable members) and `everyMember(TypeUse)` (all, also the private fields of superclasses, for the data of a record and for `ExtraMethods`). `java.lang.Object` has no members in either.
- D1: the types come from `Types.asMemberOf`, and the nullness from the declaration through `Supertypes.substitute`, because javac drops the annotations of type arguments.
- The risk "a raw type is refused with a reason" is changed: the members of a raw type have the erasures, as Java gives them. This needs no rule of its own, and the generated code compiles.

## Decisions during the implementation

- A wildcard in a source is captured, and a read gives its upper bound. A type argument inside a result, such as that of the `List<T>` of a `Box<? extends Number>`, keeps the captured type in its description: a `List` of the captured type is no `List<Number>`, so the elements are mapped. A target with a wildcard is refused.
- A member is usable if its class and each class around it is accessible, it is accessible itself, and it declares no checked exception. A constructor of a class that cannot be created is never given.
- The classes that the type of a usable member or of its parameters names must be accessible too, with type arguments, array components and wildcard bounds. This also refuses a member whose value no generated code would have to name, such as one for an `Object` target: whether code names a type depends on the whole plan, and one rule is easier to state than two.
- A field that a class below hides with a field of the same name is no member. A constant of an interface with the same name as a field of a class is not examined.
- D3: the error for a hidden member comes from asking the strategies again with all members shown (`HiddenMembers`). No second naming convention exists.
- D4: the name stage selects the type of an overloaded property, not the search (`Overloads`, `PropertyTypes`), and the binding records it. The search needs one type for each goal, and the parts of the property are checked against it. The tiers are: the declared type of the source (structure case 1); the same type as its value, without a presence around it; the most specific subtype, then the most specific assignable type (boxing) of the value; a type that a method gives from the source or its value. Cost never selects, and the order of declaration has no effect.
- D4, absence: if the source can be absent and there is no `defaultValue`, the types that accept absence are asked first, else all. With a default, the source of the default stands below the member.
- D4, no source type (a constant, or declared parts only): the declared parts leave the types that have a form, and of these those with every declared name. More than one is an ambiguity. After an ambiguity the parts of the member are not checked, so one mistake gives one error.
- D4, known limit: a method counts for the last tier if it gives the type and one of its parameters accepts the source. It can be an `@Ambient` parameter, because the processor reads no annotation of a mapping. The result is then an error, or an ambiguity, never a value of a different source.
- A setter with a checked exception is no property. A public field is read if the getter of its name is not usable.
- A generic target gets `new X<>(...)`. A static builder factory with type variables gets them as a type witness, `X.<A>builder()`. A factory with a different number of type variables than the target has arguments is not used.
- A source path reads no static method, as it reads no static field. Before this change `a.x` could call a static `x()` or `getX()` through the instance; the list of names in the error never contained it.
- Private and static methods are excluded from the conversion methods. A protected method counts only if it is a method of the mapper itself.
- A supertype of the mapper or of a used type that does not exist, at any depth, is a transient error (`CompleteTypes`), so that a later round generates the mapper.
- `TargetCheck` passed the size limit of PMD, so `CreationCheck` and `PropertyTypes` hold the two decisions that moved out of it.

## Changes of existing tests

| Spec | Change | Class |
|---|---|---|
| `AuthorDiagnosticsSpec` "a class without a form" | the text now says "it is an interface without a builder" | announced (reason for each class that cannot be created) |
| `MemberMatrixSpec` | recorded outcomes of task 1.1 now give values or a refusal | announced |
| `ResolveCtxSpec`, `ResolveCtxDefaultMethodsSpec` | features of `membersOf`, `superclassOf` and `isX` removed with these methods | announced (SPI) |
| `AccessorSpec` | a parent is a `TypeUse`; "a parent that is not declared has no accessor" removed, the query gives it no member | same meaning |
| unit specs of accessors, assemblies and `EnumConversion` | rewritten against `Member` values of the query | same meaning |
| the same specs: private member, `java.lang.Object`, undeclared parent | the filtering moved into the query; `MemberAccessSpec` and `MemberMatrixSpec` cover it | same meaning |
| `ObjectAssemblySpec` "a property without a setter is a defect" | `NoSuchElementException` in place of `NullPointerException` | same meaning |
| `TargetCheckSpec` | features of creation and of property types moved to `CreationCheckSpec` and `PropertyTypesSpec` | same meaning |
| `ObjectAssemblySpec`, `BuilderAssemblySpec` | features of the self type of a builder removed: the query gives the return type with the type arguments, and `ConstructionMatrixSpec` covers self-typed builders | same meaning |
| `DiscoverCallableMethodsStageSpec`, `CompileResolveCtxSpec`, `ResolveCtxFactorySpec` | the deferral for a missing supertype moved to `CompleteTypes` | same meaning |
| `GoalSearchSpec`, `SearchCasesSpec`, `SourcePathCheckSpec`, `ShapeSpec` | new signatures | same meaning |

## Open

- A conversion method of the mapper with a checked exception is still called. This belongs to `remaining-fixes`.
- A sequence with a wildcard that a class declares itself, such as `List<? extends Number> getItems()`, is not mapped element by element. This is as before this change.
- A private or static method that would be the only conversion is not named in the error.
