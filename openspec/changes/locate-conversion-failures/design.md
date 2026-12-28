# Design

## Context

See `proposal.md` - Why. The search builds a graph of goals (`GoalNode`) and rules (`RuleNode`); a goal also holds refusals. `RealisationDiagnosticsStage` follows the first unreached premise of the first rule and joins strings. `DiagnosticEmitter` is the only user of the `Messager`. `DotRenderer` draws the same graph into the debug files.

## Goals / Non-Goals

**Goals:** one model of a failure; one renderer for errors; no dependence on the order of rules.

**Non-Goals:** codes for errors of declarations; a location at runtime; a format for tools; a change of the debug files.

## Decisions

### D1. A failure is data

`FailureReport`: code, method, headline, chain of `Step` (place, types, how built, subject), list of `Route` (name, reason, missing value, correction, subject) and a count of hidden routes. A builder in `validate` makes it from the graph; a renderer makes the `Diagnostic`. Ambiguity uses the same model, with each equal route shown.

Alternative: better strings in the stage. It keeps the reason for the problem: each text is made where it is found.

### D2. The chain ends where routes divide

From the root: take the routes of a goal that are shown (D3). If exactly one has exactly one unreached premise, follow it. Else end here. A set of visited goals stops a cycle. Routes are sorted by strategy class name and label.

Alternative: the route with the most progress. It is a guess, and the guess is what misleads today.

### D3. Shown routes

Shown: a refusal that applies at the place; a rule that calls a method of the author; a rule with one reached and one unreached premise; a decline with a correction. All other rules and declines are counted.

### D4. Declines

`Answer` gets the third kind `Decline`. `match` takes three consumers. The built-in method call, text conversion and number conversion declare one where the author can act. The engine records its own decline for a shape that it cannot use, such as a mandatory property that nothing supplies. Strategies stay local: they answer only the goal they get.

### D5. Locations

`Property` and `Read` get a `Subject`, set by the built-in shapes and accessors from the element of the member. It stays opaque for a strategy. The processor resolves it, names the location as `qualified.Class#member`, and gives the element to the note. Task 1.1 verifies how a note for an element from a jar looks, and if the emitter must leave it out.

### D6. Notes

`Diagnostic` gets `related`. The emitter prints a `NOTE` for each one after the error. At most eight, the nearest to the gap first.

### D7. The debug files stay

The DOT files, their two views and their stages do not change, apart from what `Refusal` needs. They do not show declines. The error names neither a file nor the debug option.

A text dump with a reference in the error was planned. A check on 2026-12-28 with Gradle 9.6.1 showed that a failed incremental compilation restores the last file of the `Filer` or leaves none. The check is on the branch `blocked/locate-conversion-failures`.

## Findings and decisions of the implementation

- **Task 1.1.** javac 25 shows a note on an element from a jar as `Note: <text>`, without a file and a line. The emitter has no such rule: the report gives no related location for an element that is not in a source, so the limit of eight counts only notes that an IDE can open. An element is in a source if its outermost class was a root element of a round (`Elements` has no portable query for this in Java 11).

## Risks / Trade-offs

- [The chain or the routes are too long] → Only counted routes, eight notes. Check with real mappers in task 5.
- [Many tests compare texts] → Change them with the stage that changes the text.
- [A third-party strategy compiles only if it does not call `match`] → Part of the major release.

## Migration Plan

Breaking: the texts of errors and `Answer.match`. The migration page names them.
