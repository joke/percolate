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

Shown: a refusal that applies at the place; a rule that calls a method of the author; a rule with at least one value that the source already gives; a rule whose values without a plan are all places of their own; a decline with a correction. All other rules and declines are counted.

A value is a place of its own if it is a member, an element, the content of a presence type, a branch or the value for the other cases, if it is a part of a declared source path, or if its target has declared parts. An intermediate value of a conversion is no place: the author did not write its type.

### D4. Declines

`Answer` gets the third kind `Decline`. `match` takes three consumers. The built-in method call, text conversion and number conversion declare one where the author can act. The engine has its own decline for a shape that it cannot use, such as a mandatory property that nothing supplies. Strategies stay local: they answer only the goal they get.

### D5. Locations

`Property` and `Read` get a `Subject`, set by the built-in shapes and accessors from the element of the member. It stays opaque for a strategy. The processor resolves it, names the location as `qualified.Class#member`, and gives the element to the note. Task 1.1 verifies how a note for an element from a jar looks, and if the emitter must leave it out.

### D6. Notes

`Diagnostic` gets `related`. The emitter prints a `NOTE` for each one after the error. At most eight, the nearest to the gap first.

### D7. The debug files stay

The DOT files, their two views and their stages do not change, apart from what `Refusal` needs. They do not show declines. The error names neither a file nor the debug option.

A text dump with a reference in the error was planned. A check on 2026-12-28 with Gradle 9.6.1 showed that a failed incremental compilation restores the last file of the `Filer` or leaves none. The check is on the branch `blocked/locate-conversion-failures`.

## Findings and decisions of the implementation

- **Task 1.1.** javac 25 shows a note on an element from a jar as `Note: <text>`, without a file and a line. The emitter has no such rule: the report gives no related location for an element that is not in a source, so the limit of eight counts only notes that an IDE can open. An element is in a source if its outermost class was a root element of a round (`Elements` has no portable query for this in Java 11).

- **Codes.** `no-conversion`, `refused`, `no-source`, `using-misfit`, `using-null`, `ambiguous` and `ambiguous-using`, each as `[percolate:<code>]`.
- **First line.** `[code] <method>: <headline>`, without the method if the headline names it. The headlines keep their old wording, apart from the place that a reason gets, and each advice moved to a `| fix:` line. What `@Map` names with `using`, and an unusable method, stay in the headline, because they are a part of the reason. javac indents the later lines by two spaces.
- **Chain.** One `chain` line for each value. The reads of a source path are a part of the place that they feed, and are locations. The content of a presence type and a branch stand at the place of their parent, but have a different type, and get a line of their own. A step says how the value is built: `by` the rule, or each rule that needs the same next place, or in words for elements, map entries, the content of a presence type and branches. An internal label such as `each` or `present` is not readable.
- **Shown routes (D3).** The rule for places of D3 comes from the implementation: without it, a nested constructor parameter is not reached. The chain follows a shown route with exactly one unreached premise of this kind, if each such route needs the same goal. Routes are sorted by strategy, label and called method, so that overloads have one order.
- **Several gaps.** If one rule at the end of the chain needs several places, there is one error that names each gap in its headline, and the chain goes on from each place to its own gap. A branch selection gives one error for each branch without a plan. A fallback refusal at such a rule, such as the call of the method itself, says less than the names of the gaps and does not replace them: it stays the first part of the headline, and the gaps follow it. A route names the types that the source path gives, not the type at its start.
- **Refusals.** The headline is the nearest refusal that is no fallback, along the goals below the start of the chain, else a fallback at the place of the gap. If there is more than one, the first in the order of the texts is the headline, and all are routes. A fallback in the headline has the code `no-conversion`, because it says that a conversion is missing; the code `refused` is for a reason of a strategy. The headline names the place of its refusal: if the text does not, `(at <place>)` follows it. The return value needs no such addition, because the method names it. So a method has one error, not one for each text. A correction of a refusal is applied at the place of its own goal. If a refusal that is no fallback has a correction, the corrections of declines are not repeated as `fix` lines. A fallback says only that a conversion is missing, so it does not hide them.
- **Fix of a missing conversion.** The corrections of the declines of the gap, else `Add a method such as '<target> convert(<source> source)'`.
- **The engine's decline (D4).** It is derived in the validate stage for the goal at the gap, not recorded in the search, so a mapper with a plan does not compute shapes for it. It declines a type whose form needs parts that nothing supplies.
- **Declines of the built-ins.** The method call declines if no method takes the source and gives the target. The text conversion has a correction only if a form lacks the direction. The number conversion has none.
- **Notes.** The note text is `[code] <location>`. `SourceTypes` holds the root types of each round, and replaces the set of `MapperStep`.
- **Main specs.** Those that name an error were checked. At the archive, four more requirements were found that the change contradicts, and were added to the deltas: the refusals of a return value are one error with a headline and routes (`strategy-refusals`); the signature in the first line can name an ambient type (the self-call error); an ambiguity stands at the method; and there is no generic "no plan" message (both in `realisation-validation`).

## Risks / Trade-offs

- [The chain or the routes are too long] → Only counted routes, eight notes. Check with real mappers in task 5.
- [Many tests compare texts] → Change them with the stage that changes the text.
- [A third-party strategy compiles only if it does not call `match`] → Part of the major release.

## Migration Plan

Breaking: the texts of errors and `Answer.match`. The migration page names them.

## The errors of the three examples

The texts that the manual includes. Each one leads to its correction without a debug file.

`OrderMapper`:

```text
[percolate:no-conversion] map(examples.errors.OrderMapper.Request): no conversion from java.lang.String to examples.errors.OrderMapper.Money for the target 'total.amount' (source 'request.total.amount')
  | chain: the return value: examples.errors.OrderMapper.Order from examples.errors.OrderMapper.Request, built by new Order(Total)
  | chain: the target 'total': examples.errors.OrderMapper.Total, built by new Total(Money)
  | chain: the target 'total.amount': examples.errors.OrderMapper.Money from java.lang.String
  | route: a method of the mapper: no method takes java.lang.String and returns examples.errors.OrderMapper.Money
  | route: 1 other route stopped
  | fix: Add a method such as 'examples.errors.OrderMapper.Money convert(java.lang.String source)'
  | at: examples.errors.OrderMapper#map(examples.errors.OrderMapper.Request)
  | at: @Map on examples.errors.OrderMapper#map(examples.errors.OrderMapper.Request)
  | at: examples.errors.OrderMapper.Order#total
  | at: examples.errors.OrderMapper.Total#amount
  | at: examples.errors.OrderMapper.Request#total()
  | at: examples.errors.OrderMapper.Line#amount()
```

`BasketMapper`:

```text
[percolate:no-conversion] map(examples.errors.BasketMapper.Cart): no conversion from examples.errors.BasketMapper.Item to examples.errors.BasketMapper.Position for an element of the target 'items'
  | chain: the return value: examples.errors.BasketMapper.Basket from examples.errors.BasketMapper.Cart, built by new Basket(List<Position>)
  | chain: the target 'items': java.util.List<examples.errors.BasketMapper.Position> from java.util.List<examples.errors.BasketMapper.Item>, built element by element
  | chain: an element of the target 'items': examples.errors.BasketMapper.Position from examples.errors.BasketMapper.Item
  | route: a method of the mapper: no method takes examples.errors.BasketMapper.Item and returns examples.errors.BasketMapper.Position
  | route: building examples.errors.BasketMapper.Position: nothing supplies 'name', 'product'
  | fix: Add a method such as 'examples.errors.BasketMapper.Position convert(examples.errors.BasketMapper.Item source)'
  | fix: Name 'name', 'product' of examples.errors.BasketMapper.Position with @Map
  | at: examples.errors.BasketMapper#map(examples.errors.BasketMapper.Cart)
  | at: @Map on examples.errors.BasketMapper#map(examples.errors.BasketMapper.Cart)
  | at: examples.errors.BasketMapper.Basket#items
  | at: examples.errors.BasketMapper.Cart#items()
```

`StatusMapper`:

```text
[percolate:refused] map(examples.errors.StatusMapper.Source): no constant of Target for the source constant(s) PAUSED
  | chain: the return value: examples.errors.StatusMapper.Target from examples.errors.StatusMapper.Source
  | fix: Add a @MapEnum for each
  | at: examples.errors.StatusMapper#map(examples.errors.StatusMapper.Source)
```
