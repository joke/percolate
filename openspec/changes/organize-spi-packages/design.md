# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on is commit `99ff83a9`.

These facts limit the packages that are possible:

- `Answer` and `ConversionAnswer` have a package-private constructor, so that only the SPI can extend them. `Rule`, `ConversionStep`, `Refusal` and `Decline` extend them, so these six types need one package.
- `FormedCodegen` is package-private, and only `Codegen` uses it.
- `Extensions` in the processor sorts the extensions by their class name. `GapRoutes` also sorts the routes in an error by it.
- The rule `spi-depends-on-neither-side` matches only the exact package `io.github.joke.percolate.spi`, because the built-in extensions are below it today. A type in a subpackage would not be examined, and the rule would still pass.
- The annotation processor for `@NullMarked` generates a `package-info` for each package, so a new package needs no file (see `null-marking`).

This change is no shift in the architecture. No module gets a new dependency, and no type changes its task.

## Goals / Non-Goals

**Goals:**

- An author finds the types of a role in one package.
- The moves are mechanical, so that a reviewer can separate them from real edits.
- Each architecture rule examines at least the same classes as before.

**Non-Goals:**

- No packages without cycles. `module-boundaries` says why percolate does not demand this.
- No new visibility. No member of the SPI becomes `public` for a move.
- No new package for the modules `reactor` and `reactor-blocking`. They are outside of `spi` already.

## Decisions

### D1: One package for each purpose

| Package below `io.github.joke.percolate.spi` | Types |
|---|---|
| (the package itself) | `Extension`, `CompilerOption`, `ResolveCtx`, `ExtensionQuestions`, `Subject`, `Subjects`, `Weights` |
| `accessor` | `Accessor`, `Read` |
| `construction` | `Construction`, `Shape`, `Property` |
| `container` | `Container`, `Sequence`, `Presence`, `ContainerView` |
| `conversion` | `Conversion`, `RuleStrategy`, `TextForm`, `Goal`, `Place`, `Answer`, `ConversionAnswer`, `ConversionStep`, `Rule`, `Premise`, `Refusal`, `Decline` |
| `directive` | `DirectiveReader`, `DirectiveSink`, `LevelSink`, `CallableSink`, `DirectiveInput`, `Reversal`, `Visibility`, `UnmappedLevel`, `UnmappedSide` |
| `code` | `Codegen`, `FormedCodegen`, `CodeContext`, `Body`, `MemberRequest` |
| `method` | `CallableMethods`, `MethodCandidate`, `CallParameter`, `ResolvedMethod`, `Receiver`, `ThisReceiver` |
| `type` | `TypeUse`, `Nullability`, `Modifiability`, `TypeQuestions`, `Member`, `MemberQuestions` |

The first five subpackages contain the roles. The last three contain what the roles use together.

```mermaid
flowchart TD
    subgraph roles [Packages with a role]
        accessor
        construction
        container
        conversion
        directive
    end
    subgraph shared [Packages that the roles use]
        code
        method
        type
    end
    accessor --> code
    accessor --> type
    construction --> conversion
    construction --> type
    container --> code
    container --> type
    conversion --> code
    conversion --> directive
    conversion --> method
    conversion --> type
    method --> type
    type --> container
```

The diagram does not show the package `spi` itself. Each package with a role uses it, and it uses `container`, `conversion`, `method` and `type`, because `ResolveCtx` answers questions about them. `TypeUse` uses `ResolveCtx` and `ContainerView`. So there are cycles through `ResolveCtx` and `TypeUse`. They exist between the same types today.

*Alternative: one package for each group of two or three types, such as `text` for `TextForm`.* A package with one type does not help an author. `TextForm` describes conversions from and to a text, so it is in `conversion`. Rejected.

*Alternative: `RuleStrategy`, `Rule` and the answers in a package `rule`, apart from `Conversion`.* `ConversionStep` must be in the package of `Answer`, so a conversion would need both packages in each case. Or the constructors become `public`, and an extension can add a kind of answer that the engine does not know. Rejected.

*Alternative: a package `api` and a package `internal`.* Each type except `FormedCodegen` is for authors. Rejected.

### D2: The package itself contains only shared types

A type stays in `io.github.joke.percolate.spi` if more than one role uses it and no subpackage is for its purpose. `Weights` stays there, because an accessor and a conversion both state a weight.

`Extension` stays for a second reason: its name is the name of the service file. A move would make each registration without effect, and percolate could not report it. The migration from 1.x already has this trap one time.

### D3: The built-in extensions are in `io.github.joke.percolate.builtins`

The subpackages stay as they are, such as `builtins.container`. The packages of the other extensions have the same form: `io.github.joke.percolate.reactor` and `io.github.joke.percolate.reactorblocking`.

*Alternative: `io.github.joke.percolate.strategies.builtin`, as the name of the module.* It is longer and says nothing more. "Strategy" is also only one of the roles now. Rejected.

### D4: The order by class name changes, and nothing may depend on it

Today `...reactor` is before `...spi.builtins`. After the move, `...builtins` is before `...reactor`. The order inside of the built-in extensions stays the same.

| User of the order | Effect |
|---|---|
| The plan | None. `expansion-strategy-spi` demands that the order has no effect. |
| `ExtensionQuestions.viewOf` | It takes the first container that fits. Only a class that extends a container of `reactor` and a built-in one, such as a `Flux` that is also a `List`, can get a different view. |
| The routes in an error | A built-in route can now be before a route of `reactor`. |

The first and the second row need no code. For the third row, an expected text in a spec can change its order, and nothing else.

*Alternative: a name that sorts after `reactor`.* A name that is selected for its order would be a hidden rule. Rejected.

### D5: The rules for the architecture change before the types move

1. The built-in extensions move first. Then nothing else is below `io.github.joke.percolate.spi`.
2. `spi-depends-on-neither-side` then examines `SPI_TREE` in place of `SPI`. The constant `SPI` has no user after that, so it becomes the constant for the tree.
3. A new negative fixture is in a subpackage of the SPI. It fails with the old rule, so it proves the change.
4. Only then the types of the SPI move.

`EXTENSION_MAY_NOT_TOUCH_THE_GRAPH` names `spi.Extension`, which stays. The stubs of the roles in `archRulesTest` move to the packages of D1, so that they show the real names.

### D6: `SwitchStyle` is next to `SwitchStyles`

It moves to `io.github.joke.percolate.builtins`, because `enumconversion` and `subtype` both use it. Its Javadoc becomes a `//` comment, as `internal-javadoc-policy` demands for this module.

### D7: The Javadoc states what an author gives, gets and must do

These types name a change or a design decision today: `DirectiveInput`, `DirectiveReader`, `DirectiveSink`, `MemberRequest`, `Subject`, `Subjects` and `Visibility`.

These also describe parts of the engine, such as "the stage", "the composer" or "the core": `DirectiveSink`, `LevelSink`, `MemberRequest`, `ResolveCtx`, `Subjects` and `Visibility`.

For each sentence, one of these applies:

- An author depends on it: it stays, with "percolate" as the subject. Example: two requests with an equal `dedupKey` share one member.
- It is a reason for the design of the engine: it is removed. The archived change contains it.

A `//` comment of the SPI, such as the one on `MemberRequest` about its constructor, is not for authors. It stays if it still explains the code.

*Alternative: a hand-written `package-info.java` with a Javadoc for each package.* `null-marking` permits such files only where percolate's own processor compiles the sources. The table in the manual says the same. Rejected.

### D8: A move is a commit of its own

Each commit that moves types contains only the moves, the imports and the names in strings. `git mv` and a script with the table of D1 make it, and `spotlessApply` sorts the imports. A spec moves with its class. So `git diff -M` shows small differences, and a reviewer reads the real edits in other commits.

The names in strings are in `BuiltinServiceRegistrationSpec`, in the specs for `failing`, `contract` and `lookup`, in `TwoTextFormsSpec`, `SubtypeErrorSpec` and `MapAllDirectiveReaderSpec`, and in the service file of the test sources. A search for `percolate.spi.builtins` finds each one.

## Risks / Trade-offs

- [A rule for the architecture matches nothing after the move, and passes] → D5: the negative fixture in a subpackage, and the rule changes before the types move.
- [A filter by package name in a spec finds nothing, and the spec passes] → `BuiltinServiceRegistrationSpec` compares complete sets, so an empty result fails.
- [An open branch has conflicts in nearly each file] → Start only after #117 is merged, and with no other open branch.
- [`null-marking`: a test package in `strategies-builtin` loses its hand-written `package-info.java`] → The file moves with its package, and a task verifies it.
- [A type is in a package that an author does not expect] → The manual lists each type with its package. After 2.0.0, a correction is a breaking change.

## Migration Plan

An author changes the imports with the table on the migration page. No code changes. There is no period with both names: 2.0.0 breaks the SPI already, and an old extension does not compile with it.

## Choices made during the implementation

- `CodegenSurfaceSpec` moved to `code`, with `Codegen` and `Rule`, which it is about. It looks for the removed types, which include `SwitchStyle`, in `io.github.joke.percolate.spi` and in all its eight subpackages, as the delta spec of `expansion-strategy-spi` demands. A second feature finds a present type in each of these packages, so a wrong path cannot pass unseen.
- A `{@link}` that needed an import only for the Javadoc is a `{@code}` now.
- "The engine" and "the core" are "percolate" or are removed in all Javadoc of `spi`, also in types that D7 does not list.
- The longer names made the formatter wrap some `//` comments in the commit of the move.
- Ten test packages of `strategies-builtin` had no hand-written `package-info.java` before the move. `null-marking` demands one, and task 3.2 verifies it, so a commit of its own adds them.
- The page for authors names the packages `code`, `method` and `type` in a second table.
