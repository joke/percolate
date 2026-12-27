# Design

## Context

See `proposal.md` for the reason and `specs/unmapped-properties` for the behaviour. These facts of the present code shape the design:

- `TargetCheck` and `SupplyCheck` compare the declarations with the `Shape` of the target before the search. `Property` says if a property is mandatory, optional or an extra.
- `ResolveNamesStage` resolves each method and gives a `MethodTree` with a `Binding` for each part. After this stage, each source path is known, also one from a `@MapAll`.
- `SourceReads.properties` gives the names that a path can read. The list contains each method without parameters, such as `toBuilder` and `copy`, because it only serves the text of an error.
- `ResolveCtx.everyMember` gives also private fields and the fields of superclasses. `ExtraMethods` already uses it for the data of a class that has a builder.
- `DirectiveReader.read` gets a method only. `SharedSignatures` and `RefuseIgnoredDeclarationsStage` run the readers too.
- `ProcessorOptions` has nine constructor parameters. PMD reports ten, so `HelperStyle` is a value of its own.
- `ReportRuleWarningsStage` reports warnings at the end, and only for a mapper without an error.
- `@Unset` was added after 1.3.2, so no release contains it.

Certainty: the present behaviour was checked with compiled mappers. The code was read, and nothing was prototyped. Certainty is high for D1, D3, D5 and D6, and medium-high for D2 and D4.

## Goals / Non-Goals

**Goals:**
- One vocabulary and one mechanism for both sides.
- No message for something that is no data.
- No change of a mapper that uses the defaults.

**Non-Goals:**
- An analysis of the code of a method of the author.
- A check that needs the selected plan. The declarations are sufficient.

## Architecture

**There is no shift in the architecture.** The check of the source is a second question at the place where the check of the target already is: after the names are resolved, and before the search. The engine still reads no annotation. The SPI grows by one optional method of `DirectiveReader` and by a small sink for the mapper type.

```mermaid
flowchart LR
  O["compiler options"] --> L["levels of a method"]
  M["@Unmapped at the mapper"] --> R1["reader"] --> L
  E["@Unmapped at the method"] --> R2["reader"] --> L
  I["@Ignore"] --> R2
  L --> T["check of the target<br/>is each property set?"]
  L --> S["check of the source<br/>is each property read?"]
  T --> B["tree of bindings"]
  B --> S
  T --> N["errors now,<br/>warnings at the end"]
  S --> N
```

What the check of the source does for one method:

```mermaid
flowchart TD
  A{"declarations build<br/>the target from parts?"} -->|no| Z["no check"]
  A -->|yes| X{"a name is wrong<br/>or rejected?"}
  X -->|yes| Z
  X -->|no| P["objects: parameters without @Ambient,<br/>and each source of a @MapAll"]
  P --> W{"a path ends at the object<br/>or above it?"}
  W -->|yes| Z2["all is read"]
  W -->|no| Q["data of the object<br/>without the names that are read<br/>and without the ignored names"]
  Q --> V["one message with the level of the method"]
```

## Decisions

### D1. Two annotations: one for the level, one for the names

```java
@Target({TYPE, METHOD})
public @interface Unmapped {
    Level target() default INHERIT;
    Level source() default INHERIT;
    enum Level { INHERIT, ERROR, WARN, IGNORE }
}

@Target(METHOD) @Repeatable(IgnoreList.class)
public @interface Ignore {
    String[] target() default {};
    String[] source() default {};
}
```

`INHERIT` means the next outer place. An explicit `INHERIT` is equal to a member that is not written. `@Ignore` with both members is refused by its reader, because the user finds such a line hard to read. The members have the names of the members of `@Map`.

Alternative: members of `@Mapper` for the levels. Rejected: a method needs an annotation too, and two places would have two forms.

Alternative: `@Unset` stays, and a second annotation is for the source. Rejected: two words for the same decision. No release contains `@Unset`, so this is the time to change it.

### D2. The levels come through the reader

A reader is the only one that reads an annotation of percolate. So `DirectiveReader` gets a method for the type:

- `default void readMapper(TypeElement mapper, LevelSink sink)`, which does nothing by default.
- `LevelSink` has one method that declares a level for a side. `DirectiveSink` extends it, and also gets `ignoreTarget` (the new name of `unset`) and `ignoreSource`.

The type of the sink makes it impossible to declare a binding at a mapper type. The SPI has its own type for the level, without `INHERIT`, because the module `spi` does not know the module `annotations`. The reader leaves out a side that is not written.

`DiscoverMappingsStage` reads the mapper type one time, and puts the levels of the method, the mapper and the options together. `MethodDirectives` then has one level for each side, and no later stage knows where it comes from.

Only the type with `@Mapper` is read. A supertype can be a part of more than one mapper, and two of them could contradict each other. A method that is inherited keeps its own annotation, as it keeps its `@Map`.

`SharedSignatures` must compare the levels and the ignored sources too. `declaresMapping` of the sink must count them, so that they are refused at a method with a body.

### D3. The check of the target uses the level

`SupplyCheck` divides the properties without a supply. A mandatory one is always an error. An optional one follows the level: with `ERROR`, one error names all of them together with the mandatory ones, as today. With `WARN` or `IGNORE`, its name goes into the ignored names of the `Binding`, so the generated code is the same as with `@Ignore`. A `@MapAll` without an effect stays an error at each level.

### D4. What the source is asked for

A new class in the package `resolve` gives the names: those of `SourceReads.properties` that are also data. Data is an instance field that is not `transient`, of the type or a superclass, or an abstract accessor whose result is not the type itself. Names are compared without their case, as `ExtraMethods` does it. A record needs no rule of its own, because each component has a field. `SourceReads` already looks into an `Optional`.

The two conditions belong together. A field that no path can read cannot be mapped, so asking for it is useless. A name without a field is calculated, or it is a method such as `toBuilder`.

`ExtraMethods` has a similar rule, but it answers a question about a builder and leaves out the type of the builder. The two stay separate. If the implementation shows that the part for fields and accessors is equal, it moves into one place.

Alternative: ask for each getter. Rejected by the author of this project: only data counts. A getter such as `isAdult()` or `getFullName()` would need an `@Ignore` in each strict mapper.

Alternative: a new method of the SPI, so that a strategy says what is data. Rejected for now: it is only necessary for classes such as Protobuf messages, whose fields have the names `name_` and `bitField0_`. For them, the check finds nothing. The manual says it.

### D5. What is read

The check collects the source paths of the resolved tree, so it does not matter if a `@Map` or a `@MapAll` declares them. A property is read if one path is equal to it, goes through it, or ends at an object that contains it. The last case is a conversion or a method that gets the complete object. Percolate cannot see what the method reads. A message there would force the author to ignore a property that is in fact used.

An object is checked if it is a parameter without `@Ambient`, or if a `@MapAll` names it. If no path starts with a parameter, the message names the parameter only and not its content.

Alternative: check each object that a path goes through, as the exact mirror of the target. Rejected by the author of this project: one `id` of a customer would force an `@Ignore` for the rest of the customer. The manual shows `@MapAll(source = "order.customer")` as the way to ask for the check.

### D6. When a message is reported

An error is reported with the other errors of names, as a transient error, because a later round can add members. A warning goes into the `MethodTree` and is reported at the end by the stage that reports the warnings of the rules, so a mapper that waits for a later round gives it one time. This stage reports nothing for a mapper with an error. Its name must then say that it reports all warnings.

The check of the source does not run if the method has a wrong or rejected declaration. A path that is missing for this reason would look like a property that nothing reads.

An `@Ignore` for a source is always checked, also with the level `IGNORE`. Its question is "would the check ask for this name?", without the level. An author can thus write it before the level is raised.

### D7. A path of a source starts with a parameter

`@Ignore(source = "person.password")` has the form of the `source` of a `@Map`. For `@Ignore(source = "password")`, the present text for an unknown root already proposes `person.password`.

Alternative: permit the short form if the method has one parameter. Rejected: the name of a property can be equal to the name of a parameter, and `@Map` does not permit it.

## Risks / Trade-offs

- [A field with a different name than its accessor is not found, such as `isActive` with `isActive()`, `mName` or a Protobuf message] → The check is then silent for this property. The manual says it. A name that is asked for by mistake would be worse, because it breaks a build.
- [A method that gets the complete object hides each new field] → The manual says it. The proposal `call-methods-with-several-sources` would make such a method exact.
- [An abstract accessor such as `toBuilder()` of an AutoValue class is asked for] → One `@Ignore` leaves it out. The check is off by default.
- [Lombok runs after percolate, so an accessor does not exist yet] → The property cannot be read and is not asked for. This is the present limit of `@MapAll`, and the manual says to put Lombok first.
- [`@Unmapped` at a supertype of the mapper has no effect] → The manual and the Javadoc say it.
- [A project with `-Werror` and the level `WARN`] → The build fails, as for each other warning.
- [The rename changes many tests and pages] → It is a commit of its own, before the new check.

## Migration Plan

A mapper of the release 1.3.2 needs no change for this. A mapper that already uses `@Unset` replaces `@Unset("x")` with `@Ignore(target = "x")`. An own `DirectiveReader` that calls `unset` calls `ignoreTarget`.

## Corrections during the implementation

- `DirectiveSink.ignoreSource` came with the rename, in task group 1, not in group 2. The reader of `@Ignore` needs both methods.
- The interface of the type for a level is `LevelSink`. It has `unmapped` and also `reject`, because the reader of `@Unmapped` must refuse an annotation without a level at the mapper type. `DirectiveSink` extends `LevelSink`. The enums are `UnmappedSide` and `UnmappedLevel`.
- One class, `IgnoredPath`, holds an ignored path of the two sides.
- The check of the source is `SourceCheck`. The names of the data are in `SourceData`. A datum has one name: the property of the accessor, else the name of the method.
- With the level `IGNORE` and no `@Ignore` for a source, the check reads no type. Thus the default levels cannot cause a new message.
- A property of the target that is an error because nothing supplies it also suppresses the check of the source. The mapping for this property does not exist yet, so its source would look like a property that nothing reads.
- A branch of `@MapSubtype` reads no property for this check. Only source paths count, as the spec says.
- `StrategyOrderSpec` compiles all documentation mappers two times. Beside the other compile tests, it came near the global time limit of one minute and one time went over it. It has its own limit of five minutes now.

## Corrections after the verification

- An `@Ambient` parameter that a `@MapAll` reads is a checked object. `@Ignore` can name its properties. Before, each
  `@Ignore` with such a root was refused, although the message of the check proposed it. A property of an ambient
  parameter that is not at or below a source of a `@MapAll` is still refused.
- Two segments of a path are equal if their names are equal without their case, or if one is the name of the getter of
  the other one. A name of a getter has a capital letter after `get` or `is`. Thus `issue` is not the getter of `sue`,
  and `isActive` as a parameter is not `active`: the first segment is the name of a parameter as it is. This rule
  applies in both directions, to the paths of `@Map`, `@MapAll` and `@Ignore`. The class `PathMatch` holds it.
- A message names the class of the value of an `Optional` source, not `Optional`.
- `ResolveCtx.everyMember` also gives the package-private fields of a superclass in a different package. The check
  thus finds such a field with an accessor.
- A JDK class has no private fields for the compiler if `--release` is set. Without `--release`, the compiler can show
  them, and the check asks for them. The page of the manual says it.
