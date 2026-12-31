# Design

## Context

See `proposal.md` for the reasons. The state that this design depends on, at commit `a8fe1543`:

- `SourceReads` asks all accessors for one segment of one parent. The search, the check of a path and the check of the source all use it.
- `PathMatch` compares two paths as texts, and knows `get` and `is`. `SourceData` knows them, too, to find the property of an abstract accessor.
- `SourcePathCheck.types` already goes along a path through each accessor, and gives the types at its end. It drops the reads on the way.
- `Read` has a position (`Subject`), which each accessor of today makes from the element of the member.
- `CheckedObjects` uses `PathMatch.isSameName` also for the name of a target.

A throw-away compile test on 2026-12-31, with the level `ERROR` for the source and the `FetchAccessor` of the manual:

| Case | Result today |
|---|---|
| `fetchName()`, read by `@Map(source = "person.name")` or by `@MapAll` | error: nothing reads `person.fetchName` |
| `fetchName()`, `@Ignore(source = "person.name")` | error: it is no data |
| `getName()` and `name()`, path `person.name` or `person.getName` | compiles |
| `String isOpen()` and `String open()`, path `person.isOpen` | compiles, although nothing reads `open()` |
| `String isOpen()` and a public field `open`, path `person.isOpen` | compiles |
| `@MapAll(target = "Address", over = ...)` for the property `address` | the name is accepted |
| The same with `target = "ADDRESS"` or `target = "getAddress"` | error: the target does not exist |

The last two rows show that the rule for `get` and `is` has no effect for a target. `TargetCheck` refuses such a name before, and the check of the source then does not run.

Not tested at the time of the plan: the new comparison itself, and its time for a class with many properties. See "Measured
time" below.

## Goals / Non-Goals

**Goals:**

- The check and the generated code cannot disagree about what a segment reads, because both use the same `Read`.
- An author of an accessor cannot forget the member without an error of the compiler.
- `PathMatch` stays a plain comparison, which asks no accessor.

**Non-Goals:**

- No new query of the SPI. `Accessor` keeps its two methods.
- Objects at two spellings of one path, such as `order.customer` and `order.getCustomer`, stay two objects of the check, as today.
- The search does not change. It continues to select a read by its weight.

## Decisions

### D1: A `Read` has a member or says that it has none

`Read` has an `Optional<Member>` and two factory methods in place of its constructors:

| Factory | Use |
|---|---|
| `Read.of(member, label, weight, codegen)` | The read of a getter, a method or a field. The type of the member is the result. |
| `Read.withoutMember(label, weight, codegen, result)` | A read such as `node.get("x")`, where one method reads many properties. |

- `read.withResult(type)` gives the same read with a different result. `SourceReads` needs it for a value after an absent parent. An accessor needs it if its code gives something else than the member, for example `null` in place of a default value.
- `Read.at` is removed. The position of an error comes from the element of the member, so there is only one statement about it. A read without a member has no position, as `KeyedFixtureAccessor` today.
- `getSubject` stays, because the search passes the position on.

*Alternative: an optional method `reading(member)` beside the constructor.* It is no break, but a forgotten call is silent, and the check then compares only names. This is the error of today. Rejected.

*Alternative: only the `Element`, not the `Member`.* It is enough for the comparison, but the check also needs the modifiers and the type of the member. Rejected.

### D2: A path is resolved one time, then compared

A new class `SourcePaths` goes along a path through `SourceReads` and gives a `SourcePath`. It replaces `SourcePathCheck.types`, which makes the same walk today.

```mermaid
flowchart LR
    T["path as text<br/>person.name"] --> S[SourcePaths]
    R[SourceReads] --> S
    A["accessors"] --> R
    S --> P["SourcePath<br/>segments with name and members<br/>types at the end"]
    P --> M["PathMatch<br/>compares two paths"]
    M --> C[SourceCheck]
    P --> C
```

- A segment has its name and the elements that the reads of all accessors state. The first segment is a parameter and has no element.
- `SourcePaths.below(path, name)` adds one segment to a resolved path, so the check of the properties of an object does not start at the parameter each time.
- A path that does not exist, such as one that a reverse derives, has segments without elements after the wrong name. Its names are still compared.
- `Checked` of `SourceCheck` holds a `SourcePath` in place of a path and its types. The text of an error uses the names, so no text changes.

*Alternative: `PathMatch` gets the types along both paths.* It would then ask the accessors itself, for each pair of paths, and each caller would have to carry the types. Rejected.

### D3: Two segments are equal if they share an element or have the same name

`PathMatch` compares position by position:

1. The first segments must have the same name, with the same case.
2. Two later segments are equal if one element is in both, or if their names are equal without regard to the case.

- The comparison uses the `Element`, not the `Member`, because each query makes new `Member` objects, and their types can differ with the parent.
- One common element is sufficient. The segment `name` of a class with `getName()` and `name()` reads both, and `getName` reads one of them. This compiles today and stays so.
- The comparison of the names stays for reads without a member and for a path that does not exist.

This changes the case `String isOpen()` beside `open` in the table above. `GetterPathResolver` does not read `open` with this method, so the path `isOpen` does not read `open`. The value of `open` is lost, and the check exists to say so.

*Alternative: keep the rule for `get` and `is` as a third condition.* No message changes then, but the engine still contains the convention, and the check stays wrong for the two rows with `isOpen`. Rejected.

### D4: Data follows from what a segment reads

`SourceData` asks for each property that a path can read:

- It is data if an instance field that is not `transient` has its name, without regard to the case. The field can be private, so this uses `everyMember` and no accessor.
- It is also data if one of its reads states an abstract method whose result is not `void` and not the type itself.
- Two properties that read the same element are one datum. The first one in the order of `SourceReads.properties` is asked for. No two built-in accessors list one method two times, but an accessor of a third party can list `name` for `fetchName()`, which `MethodPathResolver` lists as `fetchName`.

`propertyOf`, `isGetter`, `decapitalized` and `candidates` are removed. The rule for `get` and `is` is then only in the accessors.

### D5: The names of a target have the rule of `TargetCheck`

`TargetCheck.match` finds a property with the same name, or else one that differs only in the case of the first letter. This rule moves to a class `TargetNames`, and `CheckedObjects.member` uses it in place of `PathMatch.isSameName`. The table shows that no other spelling reaches this code, so nothing changes for an author.

A property that a different declaration replaces is a path below the object at the `over`, with the name of the target. `SourcePaths.below` resolves it as `@MapAll` does, so `name` replaces the value of `fetchName()`, too.

*Alternative: compare without regard to the case.* It accepts more than `TargetCheck`, so two properties that differ only in their case could be confused. Rejected.

### Decisions during the implementation

- `Read` includes its member in `equals`. The position of the error is no field any more; `getSubject` makes it from the
  member.
- `NamedCase` was a fourth caller of `SourcePathCheck.types`. It uses `SourcePaths.resolve`, too.
- `CheckedObjects` resolves the path of each property that is data one time for each object (`Checked.properties`), so
  the refusal of an `@Ignore` does not read them again for each path.
- "Two properties that read the same element are one datum" uses `PathMatch.isSameSegment`, so two names that differ only
  in their case are one datum, too, as before.
- `TargetCheck.match` stays as a call of `TargetNames.match`.

### Measured time (task 4.4)

A compile test on 2026-12-31 with a source of 200 properties and the level `ERROR`, median of the last 5 of 7 runs in
one JVM. "Before" is the commit before group 4.

| Case | Before | Group 4, members read each time | Group 4, members kept |
|---|---|---|---|
| one property read, 199 reported | 161 ms | 3041 ms | 133 ms |
| `@MapAll` of all properties | 1530 ms | 3668 ms | 172 ms |
| 199 properties in `@Ignore` | 8369 ms | 3718 ms | 93 ms |

Without a cache, the difference was more than one second: each property is one segment, and each segment asked each
accessor, which read all members of the class. Keeping the reads of one parent does not help, because each segment is a
different read. So `CompileResolveCtx` keeps the members of one use of a class for the mapper. The key is the type of the
compiler itself with the nullness and the modifiability of each part, because the equality of `TypeUse` compares names
only. The class is still asked for each time, so an incomplete type is still reported.

The cache lives as long as its `ResolveCtx`, which is one mapper in one round. So a member that a different processor adds
is read in the round that asks again.

### Decisions during the verification

- A use with a wildcard as a type argument is not kept. The compiler captures such a use each time its members are read,
  so a kept member would give two reads of one segment the same captured type, and the engine could accept code that
  `javac` refuses. A source with such a type and many properties is thus as slow as without the cache.

## Risks / Trade-offs

- [A class with many properties makes the check slow, because each property is read by each accessor] → The check only runs if a level, an `@Ignore` for a source or an `over` needs it. A task measures it with 200 properties. If it is slow, `SourcePaths` keeps the reads of one parent for one method.
- [A mapper with the level `ERROR` and a `String isX()` gets a new error] → The migration page names the case with its two solutions, a `@Map` or an `@Ignore`. 2.0.0 is not released, and the level is new in it.
- [An accessor states a wrong member] → The check is then wrong for this accessor, but the generated code is not. The Javadoc says what the member is for.
- [An accessor uses `withoutMember` although it reads one] → The names are compared, as today. The page for authors says when it is correct.
- [`narrow-type-seam` changes the same classes] → This change starts after it is archived. The names of the questions here (`kind`, `erasure`, `isSameType`) stay, and only take a `TypeUse`.

## Migration Plan

1. `Read` and all accessors change in one step, because the constructors disappear. The engine then still compares texts, and no behaviour changes.
2. `TargetNames`, then `SourcePaths`, each without a change of the behaviour.
3. The comparison and the data change last, together with the compile tests that show the new behaviour.

Each step is a commit that passes its tests, and `git revert` removes it.
