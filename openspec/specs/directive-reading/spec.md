# Directive Reading Spec

## Purpose

Defines `DirectiveReader`, the SPI role that translates a user-facing annotation into the engine's neutral vocabulary. Readers are service-loaded in a deterministic order and see a whole mapper method, and the mapper type for a level; they publish bindings, mappings of equal names, directive inputs, named methods, ignored properties, levels for unmapped properties, branches for subtypes, reverse declarations, reversal statements for options and branches, and outright rejections through a `DirectiveSink`, and the discovery stage does nothing but run them and assemble what they declare. For each method that percolate generates or can call, a reader gets a `CallableSink`. Through this sink, it publishes scope inputs and declares that a method is called only by its name. Nine built-in readers (`@Map`/`@MapList`, `@MapAll`/`@MapAllList`, `@MapEnum`/`@MapEnumList`, `@MapSubtype`/`@MapSubtypeList`, `@Ignore`/`@IgnoreList`, `@Unmapped`, `@Ambient`, `@OnlyByName`, `@Reverse`) cover percolate's own vocabulary, which is what makes a third-party annotation a matter of shipping a reader rather than patching the processor. Readers see only explicitly written annotation members — presence is "written", with the empty string a real value — and each annotation's shape rules belong to the reader that owns it. The engine keeps only its own two structural rules: one binding per target path, and a source path rooted at a scope input.

## Requirements

### Requirement: DirectiveReader is a service-loaded SPI role

The `percolate-spi` module SHALL define `io.github.joke.percolate.spi.directive.DirectiveReader`, discovered by
`ServiceLoader` as each other extension is (see `extension-roles`). A reader SHALL be handed one mapper
method and a `DirectiveSink` through `readMethod`, and SHALL translate the annotations it owns into sink calls.

A reader SHALL be the only party that reads a user-facing mapping annotation. The `processor` module SHALL NOT
read `@Map`, `@MapEnum`, or `@Ambient`; `@Mapper` remains core, read by the processor's own step, because it
decides **what to generate** rather than how a mapping behaves.

#### Scenario: Readers are discovered like strategies
- **WHEN** the processor starts a mapper
- **THEN** every `DirectiveReader` on the processor path is loaded via `ServiceLoader` and invoked once per abstract mapper method

#### Scenario: The processor reads no mapping annotation
- **WHEN** the `processor` module's sources are inspected
- **THEN** no class imports `@Map`, `@MapEnum`, or `@Ambient`, and only the mapper step imports `@Mapper`

#### Scenario: With no reader registered, mapping annotations are inert
- **WHEN** no `DirectiveReader` is on the processor path
- **THEN** a `@Map`-annotated method declares no bindings, and the mapper's realisation outcome reflects that — no core stage interprets the annotation

### Requirement: One built-in reader for each annotation

`strategies-builtin` SHALL ship exactly nine readers, one per annotation: a `@Map`/`@MapList` reader, a
`@MapAll`/`@MapAllList` reader, a
`@MapEnum`/`@MapEnumList` reader, a `@MapSubtype`/`@MapSubtypeList` reader, an
`@Ignore`/`@IgnoreList` reader, an `@Unmapped` reader, an `@Ambient` reader, an `@OnlyByName` reader, and a `@Reverse` reader. Each SHALL live in the feature package of the
strategies it serves.

#### Scenario: One reader per annotation
- **WHEN** the built-in readers are enumerated
- **THEN** exactly nine are registered, reading `@Map`, `@MapAll`, `@MapEnum`, `@MapSubtype`, `@Ignore`, `@Unmapped`, `@Ambient`, `@OnlyByName`, and `@Reverse` respectively

#### Scenario: A reader ships beside its strategies
- **WHEN** the `@MapEnum` reader is located
- **THEN** it resides in the same package as `EnumConversion`

### Requirement: Readers SHALL read only explicitly written annotation members

A reader SHALL determine a member's presence from `AnnotationMirror.getElementValues()`, which reports only
members the author wrote. A member written as the empty string SHALL be **present**; a member left at its
default SHALL be **absent** and SHALL carry no `AnnotationValue`. Presence SHALL NOT be decided by comparing
against a sentinel value, and SHALL NOT be decided by `String.isEmpty()`.

A repeatable annotation's container SHALL be unwrapped generically, by reading `@Repeatable` from the
annotation being sought rather than by naming each container type at every call site.

#### Scenario: A written empty string is present
- **WHEN** a method declares `@Map(target = "note", constant = "")`
- **THEN** the reader reports `constant` present with the value `""`

#### Scenario: An unwritten member is absent and carries no token
- **WHEN** a method declares `@Map(target = "x", source = "in.x")`
- **THEN** the reader reports `constant`, `defaultValue`, `format`, and `zone` absent, each with no `AnnotationValue`

#### Scenario: A repeated annotation is unwrapped generically
- **WHEN** a method declares two `@Map` annotations, which javac wraps in `@MapList`
- **THEN** the reader yields two bindings in declaration order, having derived the container type from `@Repeatable`

#### Scenario: A new annotation member needs no reader change
- **WHEN** a `String` member is added to `@Map`
- **THEN** the reader surfaces it as a directive input keyed by the member's own name, with no edit to the reader, the sink, or any core class

### Requirement: Two bindings at one target path SHALL be an error

The core SHALL reject two bindings declared at the same target path on one method, regardless of which reader
declared them, positioned at the second binding's `Subject`. This is a property of the sink, not of any
annotation: it holds for a third-party reader and for two different readers colliding.

#### Scenario: Duplicate targets from one annotation
- **WHEN** a method declares `@Map(target = "name", source = "a")` and `@Map(target = "name", source = "b")`
- **THEN** one error is reported, positioned at the second binding's subject

#### Scenario: Duplicate targets from two readers
- **WHEN** two different readers each bind the target path `name` on one method
- **THEN** one error is reported, and the message does not name either annotation

### Requirement: A source path SHALL root at a scope input

The core SHALL reject a bound source path whose first segment names no scope input of the method, positioned at
the binding's `Subject`. This is a property of the engine's own forward walk — a path it cannot begin — not of
`@Map`'s shape.

#### Scenario: A source path rooted at an unknown name is rejected
- **WHEN** a binding on `Human map(Person person)` declares the source path `["custmer", "name"]`
- **THEN** one error is reported naming the unresolvable first segment

#### Scenario: A binding with no source path is skipped
- **WHEN** a binding declares no source path
- **THEN** no source-root check applies

### Requirement: Annotation shape rules belong to the owning reader

A rule about how an annotation's own members combine SHALL be enforced by the reader that owns the annotation,
which SHALL decline to bind and SHALL `reject` with the reason positioned at the offending member. The core
SHALL hold no such rule, and SHALL report the reader's message verbatim without rewording it or naming the
annotation itself.

The report SHALL NOT be contingent on the malformed path being demanded: a violated shape rule usually leaves
nothing able to produce that path, so a candidate-scoped refusal would be silently swallowed and the author
would see only a generic "no plan" line, or an unrelated refusal at a shallower miss.

#### Scenario: Mutually exclusive members are rejected by the reader
- **WHEN** a method declares `@Map(target = "x", source = "in.x", constant = "5")`
- **THEN** the `@Map` reader declines the binding and reports the contradiction, positioned at the `constant` value

#### Scenario: A dependent member is rejected by the reader
- **WHEN** a method declares `@Map(target = "x", constant = "5", defaultValue = "0")`
- **THEN** the `@Map` reader reports that `defaultValue` requires a source, positioned at the `defaultValue` value

#### Scenario: The core holds no annotation shape rule
- **WHEN** the processor's validation stages are enumerated
- **THEN** none of them tests how the members of a mapping annotation combine

#### Scenario: A shape violation is reported even when nothing demands the path
- **WHEN** a violated shape rule leaves no strategy able to offer any candidate for that target path
- **THEN** the rule's own message is still reported, rather than only the generic no-plan diagnostic

### Requirement: The entries of the sink of a reader

A reader SHALL be able to declare a binding, a mapping of all equal names of a source, optionally laid over a second object, an option of a binding, the named method of a binding, a property that is not set, a branch of the return value for a subtype, the method that this one is a reverse of, and a rejection of a declaration. A named input is declared apart (see "A reader declares facts about a method that can be called"). A rejection SHALL be reported in each case, also if nothing uses the declared target. The declared children of a target SHALL be derived from the bound paths.

#### Scenario: A rejection
- **WHEN** a reader rejects a declaration
- **THEN** the compilation fails with the text of the reader at the position of the declaration

#### Scenario: Children of a target
- **WHEN** a reader binds `address.zip` and `address.city`
- **THEN** the target `address` has the children `zip` and `city`

#### Scenario: A branch beside a named method
- **WHEN** a reader declares a branch, and a different reader names the method of the return value
- **THEN** the branch is no option of the named method, and both have an effect

#### Scenario: Two inherited declarations with different branches
- **WHEN** two supertypes declare the same method with different branches
- **THEN** the compilation fails

#### Scenario: A mapping of equal names
- **WHEN** the reader of a third-party annotation declares a mapping of all equal names for a target
- **THEN** it has the same effect as a `@MapAll` with this target and this source

#### Scenario: A mapping of equal names over a second object
- **WHEN** the reader of a third-party annotation declares a mapping of all equal names with a second object
- **THEN** it has the same effect as a `@MapAll` with this `over`

#### Scenario: Two inherited declarations with a different second object
- **WHEN** two supertypes declare the same method with the same `@MapAll`, and only one of them has an `over`
- **THEN** the compilation fails

#### Scenario: A reverse of a third party
- **WHEN** the reader of a third-party annotation declares that a method is a reverse
- **THEN** it has the same effect as `@Reverse`

#### Scenario: Declarations of a third party
- **WHEN** the reader of a third-party annotation binds a target to a source at the first method
- **THEN** the reverse method gets the exchanged binding

### Requirement: A reader is also called for a method with a body

Percolate SHALL call each reader also for the methods of the mapper with a body, so that a declaration without an effect is found. A reader SHALL NOT need a check of its own for such a method.

#### Scenario: A third-party annotation
- **WHEN** the reader of a third-party annotation declares a binding for a `default` method of the mapper
- **THEN** percolate reports that the declaration has no effect

#### Scenario: A scope input
- **WHEN** a reader only declares the name of a parameter of a `default` method
- **THEN** percolate reports no error

### Requirement: A reader can read the mapper type

Percolate SHALL give the type with `@Mapper` to each reader one time. A reader SHALL be able to declare there only a level for unmapped properties, or reject what the author wrote. A reader that does not use the type SHALL work without a change. The `processor` module SHALL NOT read an annotation for a level itself.

#### Scenario: A level at the mapper
- **WHEN** a mapper type has `@Unmapped(source = ERROR)`
- **THEN** the reader of `@Unmapped` declares the level, and it applies to each method without a level of its own

#### Scenario: A reader of a third party
- **WHEN** a reader reads only methods
- **THEN** it compiles without a method for the mapper type

### Requirement: A reader declares levels and ignored properties

A reader SHALL be able to declare for a method a level for each side, a target path that is ignored, and a source path that is ignored. If two inherited declarations of one method differ in one of them, this SHALL be the same error as for a different `@Map`.

#### Scenario: Two supertypes with a different level
- **WHEN** two supertypes declare the same method, one with `@Unmapped(source = ERROR)` and one without it
- **THEN** the compilation fails as for a different `@Map`

### Requirement: A reader states what an option becomes in a reverse

A reader SHALL be able to state for each option that it is replaced by a different option in the reverse direction, that it is dropped, or that it cannot be reversed, with a reason. A reverse of a binding with an option without such a statement SHALL fail, unless the reverse method has an own declaration for the target.

#### Scenario: A replaced option
- **WHEN** a reader states a replacement for an option
- **THEN** the derived declaration has the replacement

#### Scenario: A reason
- **WHEN** a reader states that an option cannot be reversed
- **THEN** the compilation fails with this reason at the declaration of the reverse

#### Scenario: No statement
- **WHEN** an option of a third-party reader has no statement
- **THEN** the compilation fails, and the error asks for an own declaration

### Requirement: A reader can declare a named method without a source

If a reader declares a named method for a binding without a source, the arguments of the method SHALL be the parameters of the mapper method with the same names. A reader SHALL need no additional declaration for this.

#### Scenario: A binding without a source
- **WHEN** a reader binds the target `label` without a source and declares the named method `label` for it
- **THEN** the method gets its arguments by name

#### Scenario: A default
- **WHEN** a reader declares a default, a source for its argument, and a named method
- **THEN** the method gets the one declared source, as before

### Requirement: A reader declares facts about a method that can be called

A reader SHALL be able to declare that a parameter of a method is a named scope input, with a visibility, and that a method is called only by its name. Percolate SHALL ask each reader for this for each method that it generates or can call, also of a used type, and one time for each method. There, a reader SHALL be able to declare nothing else. A reader that declares none of them SHALL work without a change.

#### Scenario: An annotation of a third party on a called method
- **WHEN** the reader of a third-party annotation declares the parameter `order` of a method of a used type as inherited, and the mapper method publishes `order`
- **THEN** the generated code gives the value to this method

#### Scenario: An annotation of a third party that hides a method
- **WHEN** the reader of a third-party annotation declares that a method is called only by its name
- **THEN** it has the same effect as `@OnlyByName`

#### Scenario: A used type that is a mapper
- **WHEN** a used type has methods with `@Map` declarations
- **THEN** a reader can declare the names of their parameters, and cannot declare a mapping for them

#### Scenario: A reader that throws
- **WHEN** a reader throws for a parameter of a used type
- **THEN** the compilation fails with an error that names the reader

### Requirement: A reader states what a branch becomes in a reverse

A reader SHALL be able to state for each branch the same as for an option: it is replaced by a different branch in the reverse direction, it is dropped, or it cannot be reversed, with a reason. A reverse of a method with a branch without such a statement SHALL fail.

#### Scenario: A replaced branch
- **WHEN** the reader of a third-party annotation states a replacement for a branch, and a method is the reverse of the method with this branch
- **THEN** the reverse method has the replacement as a branch, after its own branches

#### Scenario: A dropped branch
- **WHEN** a reader states that a branch is dropped
- **THEN** the reverse method has no branch because of it, and the compilation does not fail because of it

#### Scenario: A reason
- **WHEN** a reader states that a branch cannot be reversed
- **THEN** the compilation fails with this reason at the declaration of the reverse

#### Scenario: Several branches with the same reason
- **WHEN** a method has three branches, and the reader states the same reason for each of them
- **THEN** the error appears one time

#### Scenario: No statement
- **WHEN** a branch of a third-party reader has no statement
- **THEN** the compilation fails, and the error names no annotation for the branch

### Requirement: The reverse of an option is a part of its declaration

If two supertypes declare one method, and an option or a branch has a different slot or a different statement about its reverse in the two declarations, percolate SHALL report the same error as for a different `@Map`. This SHALL NOT depend on a reverse method in the mapper. The names of the supertypes SHALL NOT have an effect.

#### Scenario: Different replacements
- **WHEN** two supertypes declare the same method with an equal option, and the reader states a different replacement for each
- **THEN** the compilation fails, and the error states that the declarations are different

#### Scenario: A statement in one declaration only
- **WHEN** two supertypes declare the same method with an equal branch, and the reader states only for one of them that it is dropped
- **THEN** the compilation fails, and the error states that the declarations are different

#### Scenario: An enum mapping in a generic supertype
- **WHEN** two supertypes declare the same method with an equal `@MapEnum`, and the source is a type variable in one of them
- **THEN** the compilation fails with the same error for each order of the names of the supertypes

#### Scenario: Equal statements
- **WHEN** two supertypes declare the same method with an equal option and an equal statement about its reverse
- **THEN** the mapper compiles, and a reverse uses this statement
