# Proposal

## Why

If percolate cannot map a method, the author gets one place and one sentence. The error follows only the first route of the search, it does not show the steps that lead to the gap, and it does not point to the other locations that are involved. The library maps at compile time, so this is where a failure must be easy to trace, for a person and for an AI agent.

The architecture causes this: a diagnostic is one position and one finished text, and several stages and strategies make that text.

## What Changes

- **BREAKING**: a failure of the search becomes data: a code, a headline, the chain of places from the result of the method to the gap, the routes that were tried with the reason why each one stopped, and possible corrections. One part of the processor makes all texts from this data. The SPI can change.
- The error shows the chain and each route that was tried. It leaves out detail that does not help. The design gives the rule for this.
- Each error has a stable code and labelled lines.
- The error shows a route only if the author can act on it. It counts the other routes.
- A strategy can say why it offers no route.
- Each related location of an error is also a compiler `note` at that element, so that an IDE and an agent can open it.
- The error alone names each location, without the notes. The option `-nowarn` removes notes.
- **BREAKING**: a text dump replaces the DOT files. It shows the same data without the rule that leaves out detail, as an indented outline. The error says where the dump is.

Not in this change:

- The location of a failure at runtime, for example the element of a stream that has a wrong text. It would make the generated code slower and longer.
- A drawing of the graph, in DOT or in ASCII.
- A second output format for tools.

## Experiment

A small processor gave one error and four notes. It was compiled with javac 25 and with the Gradle wrapper of this repository on 2026-12-28.

| Question | Result |
|---|---|
| Does each note have a file and a line? | Yes, if the element is in a source of the compilation |
| Element of a dependency | The note has the text, but no file and no line |
| Two notes at one position | Both stay |
| `gradle -q`, `-Xmaxwarns 1` | The notes stay |
| `javac -nowarn` | The notes are removed. The error stays |
| Text with several lines | The compiler puts the source line after the first line of the text |

The last result means that the first line of each message must be complete on its own.

The same project in IntelliJ, run by the user:

| Question | Result |
|---|---|
| Are the error and the notes shown, each with its file and line? | Yes |
| The note without a file and a line | It is not in the tree |
| Text with several lines | The title in the tree joins the lines without a space |
| Number of entries | The error and some notes appear two times. Gradle prints the output of a failed compilation two times, which is probably the cause |

A location without a source file is thus visible only in the text of the error.

Not checked: Maven, the Eclipse compiler, and javac 11.

## Capabilities

### New Capabilities

- `failure-report`: the content of an error of the search, its code, its notes and the text dump.

### Modified Capabilities

- `diagnostics`: a diagnostic has more than one location.
- `realisation-validation`: the error shows each route, not only the first one.
- `graph-debug-output`: the text dump replaces the DOT files.
- `processor`: one dump stage replaces two.
- `code-generation`, `nullability`: they no longer name the DOT output.
- `strategy-refusals`: the reason of a refusal is a part of the data.
- `user-manual`: how to read an error, the codes and the dump.

## Impact

- `spi`: `Refusal` and possibly `Rule` give data, not finished text. A strategy of a third party must change.
- `processor`: the model of a failure, its renderer, the notes and the dump. `DotRenderer` is removed.
- `strategies-builtin`: each refusal changes.
- Many tests compare texts of errors. They must change.
