# Proposal

## Why

`ExpansionStrategy` puts four different questions into one interface. Each of the 33 strategies of percolate answers exactly one of them, but each author sees all of them, with nine kinds of rules and ten kinds of premises. The other extensions (containers, text forms, readers) are second class: they cannot declare a compiler option, and an exception in one of them blames a different class or stops the compiler. Version 2.0.0 already breaks the SPI, so this is the time to correct it.

## What Changes

**This is a shift in the architecture.** Until now, one interface asks all questions of a strategy, and each other extension has a service of its own. After this change, there is one interface for each role, and one service for all.

- **BREAKING** `ExpansionStrategy` is removed. An author implements the role that fits the question:

  | Role | Question |
  |---|---|
  | `Conversion` | how does a plain value become a different one? |
  | `Construction` | how is this type built? |
  | `Accessor` | what does this segment of a path give? |
  | `Sequence`, `Presence` | what is this container? |
  | `TextForm` | what is the text of this type? |
  | `DirectiveReader` | what does this annotation declare? |
  | `RuleStrategy` | which rule of any kind reaches this goal? (advanced) |

- **BREAKING** `Extension` is the common supertype of all roles, and the only service. A class is registered one time with `@AutoService(Extension.class)`, and percolate finds its roles from its interfaces. This replaces the services `ExpansionStrategy`, `Container`, `TextForm`, `DirectiveReader` and `NonNullContent`. A registered class without a role is an error.
- Each extension can declare compiler options, and an exception in it is an error that names its class.
- **BREAKING** `Conversion` and `Accessor` are interfaces, not base classes. A conversion can give only a conversion step, a refusal or a decline. A wrong kind of rule no longer compiles.
- One class can have more than one role, with one instance for all of them. No two roles have a method or a nested type with the same name and a different meaning. A class that is a `Sequence` and a `Presence` is an error.
- **BREAKING** A container states the name of its type one time. `matches`, `erasure` and the service `NonNullContent` are removed. Percolate derives from the container that its content is never `null`.
- An accessor describes only how a present object is read. Percolate handles an absent object in one place. This corrects generated code that does not compile if a parameter has the name `present`.
- A form of construction can say why a type does not have it. The error for a type that cannot be created then also contains the forms of a third party.
- **BREAKING** `DirectiveReader.read` is `readMethod`.

Not in this change, each has a proposal of its own:

- one contract for generated code (`unify-code-contract`)
- decisions that some strategies make, but the engine should make (`move-shared-decisions-into-engine`)
- a smaller `ResolveCtx` (`narrow-type-seam`)
- the reverse of branches and fills (`reverse-branches-and-fills`)
- packages and Javadoc (`organize-spi-packages`)

## Capabilities

### New Capabilities

- `extension-roles`: the roles of an extension, its one registration, what all have in common, and one class with several roles.

### Modified Capabilities

- `expansion-strategy-spi`: the questions go to the roles; the requirements for one interface and for base classes are withdrawn.
- `container-codegen-spi`: a container states its type name, and is a sequence or a presence type, but not both.
- `nullability`: the content that is never `null` follows from the container.
- `target-construction`: a form says why a type does not have it.
- `code-generation`: the name of a lambda for an absent object in a path.
- `strategy-refusals`: the answers of a conversion.
- `directive-reading`: the reader is an extension, and a failure in it is an error.
- `processor`: the lists that the module provides.
- `module-boundaries`: the rule for myopic strategies applies to each role.
- `source-path-resolution`, `constant-values`, `type-conversion`, `temporal-conversion`, `enum-conversion`, `setter-assembly`, `builder-assembly`, `builtin-strategy-unit-tests`: the role of each built-in extension.
- `user-manual`: the page for authors explains the roles.

## Impact

- `spi`: the interfaces above. `Goal`, `Rule`, `Premise`, `Read`, `Shape` and the interfaces for generated code stay.
- `strategies-builtin`, `reactor`, `reactor-blocking`: each class gets a role and the new registration. The logic does not change.
- `processor`: the loading of extensions, the places that ask strategies, the guard, the check of options, and the read of a path.
- `architecture-tests`: the rule for strategies finds the implementations of `Extension`.
- Third-party extensions must be migrated. The migration page shows each role before and after.
- Generated code changes only in the names of lambda parameters for an absent object in a path.
