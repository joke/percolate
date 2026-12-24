# Spec Delta

## MODIFIED Requirements

### Requirement: A hand-written package-info is the opt-out

A checked-in `package-info.java` SHALL be the mechanism by which a package opts out of the generated default. The processor SHALL skip any package whose `package-info` is part of the compilation, on the classpath, or already written in an earlier round.

A package that must resolve as unmarked SHALL therefore declare `@NullUnmarked` in a checked-in `package-info.java`.

Which packages retain a checked-in file is stated by rule in this specification, not by a comment repeated in each file.

#### Scenario: A checked-in package-info suppresses generation

- **WHEN** a package has a checked-in `package-info.java`
- **THEN** no `package-info.java` is generated for that package
- **AND** the checked-in file's annotations are the ones in effect

#### Scenario: The deliberate unmarked package survives

- **WHEN** the `io.github.joke.percolate.docs.mapannotation` package is compiled
- **THEN** its checked-in `@NullUnmarked` `package-info.java` is unchanged and in effect
- **AND** a type without an annotation in that package resolves as `percolate.nullness.default` says

#### Scenario: Retained files are exactly the rule's source sets

- **WHEN** the `package-info.java` files remaining in the source tree after conversion are listed
- **THEN** each lies in a source set that percolate's own processor compiles

### Requirement: Generated marks are only relied upon where percolate observes them

A source set that percolate's own annotation processor compiles SHALL keep its hand-written `package-info.java`, and SHALL NOT rely on a generated mark.

percolate's own annotation processor resolves nullness by reading the annotation mirrors of a `PackageElement`. A `package-info.java` created through the `Filer` is not entered until the annotation-processing round *after* the one that wrote it, so a generated mark may be invisible to a processor running in the same compilation.

**This has been measured, and percolate does NOT observe the generated mark.** With `docs/nullness/OrderMapper` — a `@Nullable` source member crossing to a non-null target member — deleting the checked-in `package-info.java` and letting the generator write it instead changed the generated mapper from

```java
return new Order(Objects.requireNonNull(form.getTrackingCode(), "..."));
```

to

```java
return new Order(form.getTrackingCode());
```

The generated `package-info.java` was present in the output directory; percolate did not see the mark and dropped the guard. This measurement is older than `percolate.nullness.default`. With its default value, a missing mark has the same result as `@NullMarked`; with the value `nullable`, the difference still exists.

The retained source sets are exactly the ones declaring `project(':percolate')` on an annotation processor configuration:

- `spi/src/test/java`
- `strategies-builtin/src/test/java`
- `percolate-smoke/src/main/java`

Every other source set SHALL be converted, because no processor in it reads package-level nullness during the compilation that generates the mark.

#### Scenario: A source set percolate's processor compiles keeps its package-info

- **WHEN** a module declares `project(':percolate')` on an annotation processor configuration for a source set
- **THEN** every package in that source set has a checked-in `package-info.java`

#### Scenario: A generated mark is not observed within the same compilation

- **WHEN** a package's `@NullMarked` is generated rather than checked in, and percolate's processor compiles that package
- **THEN** percolate resolves nullness as `percolate.nullness.default` says, and not from the mark

#### Scenario: Conversion does not change generated mapper output

- **WHEN** a module's mappers are generated before and after its `package-info.java` files are converted
- **THEN** the generated mapper sources are identical
