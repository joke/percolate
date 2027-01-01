# Spec Delta

## MODIFIED Requirements

### Requirement: Four builder conventions ship as built-in strategies

The `percolate-strategies-builtin` module SHALL ship four concrete `Construction` implementations in its assembly feature package, each registered with `@AutoService(Extension.class)` and each recognising one builder convention:

- `FluentBuilder` — a static no-argument `builder()` on the target, single-argument setters named exactly after the child (`name(v)`), and a no-argument `build()` returning the target. Covers Lombok `@Builder`, AutoValue, and most hand-written builders.
- `ProtobufBuilder` — a static no-argument `newBuilder()` on the target, setters named `setName(v)`, and a no-argument `build()` returning the target.
- `WithBuilder` — a static no-argument `builder()` on the target, setters named `withName(v)`, and a no-argument `build()` returning the target.
- `SideLocatedBuilder` — a separate builder type named `<Target>Builder` residing alongside the target, instantiated through an accessible no-argument constructor, setters named exactly after the child, and a no-argument `build()` returning the target.

Each strategy SHALL resolve the builder type, its setters, and its terminal method using only the existing `ResolveCtx` seam queries. The builder type, its entry point, its matched setters, and its `build()` method SHALL all be accessible from the generated class (see `member-access`). A type variable of the builder type or of the entry point SHALL get the type argument of the target at its place.

#### Scenario: A Lombok-style builder is assembled
- **WHEN** `Person` exposes `static PersonBuilder builder()`, `PersonBuilder.name(String)`, `PersonBuilder.age(int)`, and `PersonBuilder.build()` returning `Person`
- **THEN** `FluentBuilder` offers an operation rendering `Person.builder().name(…).age(…).build()`

#### Scenario: A protobuf-style builder is assembled
- **WHEN** `Person` exposes `static Builder newBuilder()`, `Builder.setName(String)`, `Builder.setAge(int)`, and `Builder.build()` returning `Person`
- **THEN** `ProtobufBuilder` offers an operation rendering `Person.newBuilder().setName(…).setAge(…).build()`

#### Scenario: A with-style builder is assembled
- **WHEN** `Person` exposes `static PersonBuilder builder()` and `PersonBuilder.withName(String)`
- **THEN** `WithBuilder` offers an operation rendering `Person.builder().withName(…).build()`

#### Scenario: A side-located builder is assembled
- **WHEN** a type `MyClassBuilder` sits beside `MyClass`, has an accessible no-argument constructor, single-argument setters named after the children, and `build()` returning `MyClass`
- **THEN** `SideLocatedBuilder` offers an operation rendering `new MyClassBuilder().name(…).build()`

#### Scenario: A builder of a generic class
- **WHEN** `Page<T>` has `static <T> PageBuilder<T> builder()`, and the target is a `Page<String>`
- **THEN** the generated code is `Page.<String>builder()…build()`

#### Scenario: A generic class with a builder of Lombok
- **WHEN** a generic class `Box<T>` of the same compilation has the Lombok annotation `@Builder`, and a mapper maps `Box<A>` to `Box<C>` with a method from `A` to `C`
- **THEN** the mapper compiles, and the generated code starts with `Box.<C>builder()`, independent of the order of the two annotation processors

#### Scenario: A private builder member declines
- **WHEN** a candidate builder type, its entry point, or its `build()` method is not accessible from the generated class
- **THEN** no builder strategy offers an operation for that target

#### Scenario: Strategies read only the existing seam
- **WHEN** the four builder strategies' sources are inspected
- **THEN** every type and member question routes through `ResolveCtx`
- **AND** no new method is added to `ResolveCtx` on their behalf
