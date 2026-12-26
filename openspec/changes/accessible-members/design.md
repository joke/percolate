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
