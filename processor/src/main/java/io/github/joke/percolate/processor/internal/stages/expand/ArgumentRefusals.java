package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.ParameterNames;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.processor.internal.stages.resolve.Suggestions;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.INPUT;
import static java.lang.String.join;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;

// Why a call cannot get its arguments by name. The error stands at the declaration, which names the method, and not at
// the method.
@RequiredArgsConstructor
class ArgumentRefusals {

    private static final int ONE = 1;

    private final CallRules callRules;
    private final ParameterNames names;
    private final Suggestions suggestions;

    // Why the parameters of the mapper method that the rule asks for cannot be used, or empty if they can. Unknown
    // names
    // never connect two methods.
    @VisibleForTesting
    Optional<Refusal> refusalOf(final GoalKey goal, final Rule rule) {
        final var asked = asked(rule);
        if (asked.isEmpty()) {
            return Optional.empty();
        }
        return unnamed(goal, rule, asked).or(() -> missing(goal, rule, asked));
    }

    @VisibleForTesting
    List<String> asked(final Rule rule) {
        return rule.getPremises().stream()
                .filter(premise -> premise.getKind() == INPUT)
                .map(Premise::getName)
                .collect(toUnmodifiableList());
    }

    // A method with one mapped parameter also takes a declared source.
    @VisibleForTesting
    Optional<Refusal> unnamed(final GoalKey goal, final Rule rule, final List<String> asked) {
        return rule.getCall()
                .flatMap(call -> names.unknown(call.getMethod().getMethod()))
                .or(goal.getInputs()::unnamed)
                .map(text -> unnamed(goal, rule, asked, text));
    }

    @VisibleForTesting
    Refusal unnamed(final GoalKey goal, final Rule rule, final List<String> asked, final String text) {
        final var refusal = Refusal.of(none(), text + callRules.suffix(rule));
        return asked.size() == ONE ? refusal.correcting(declareSource(goal.getInputs())) : refusal;
    }

    @VisibleForTesting
    Optional<Refusal> missing(final GoalKey goal, final Rule rule, final List<String> asked) {
        final var missing = asked.stream()
                .filter(name -> goal.getInputs().published(name).isEmpty())
                .collect(toUnmodifiableList());
        if (missing.isEmpty()) {
            return Optional.empty();
        }
        final var found =
                goal.getInputs().getAll().stream().map(Input::sourceName).collect(toUnmodifiableList());
        final var text = "no parameter of the mapper method has the name " + quoted(missing) + " of a parameter of '"
                + method(rule) + "'. The mapper method has " + quoted(found) + callRules.suffix(rule);
        return Optional.of(Refusal.of(none(), text).correcting(advice(goal.getInputs(), rule, asked, missing, found)));
    }

    // A similar name, else a source for a method with one mapped parameter.
    @VisibleForTesting
    String advice(
            final MethodInputs inputs,
            final Rule rule,
            final List<String> asked,
            final List<String> missing,
            final List<String> found) {
        final var renamed = missing.stream()
                .flatMap(name -> suggestions.similar(name, found).stream()
                        .map(similar -> "Rename the parameter '" + name + "' to '" + similar + "'"))
                .collect(toUnmodifiableList());
        if (!renamed.isEmpty()) {
            return join(". ", renamed);
        }
        return asked.size() == ONE
                ? declareSource(inputs)
                : "Give each parameter of '" + method(rule) + "' the name of a parameter of the mapper method";
    }

    @VisibleForTesting
    String declareSource(final MethodInputs inputs) {
        return inputs.implicit()
                .filter(not(input -> input.getUnnamed().isPresent()))
                .map(input -> "Declare source = \"" + input.getParameter() + "\" in @Map")
                .orElse("Declare a source in @Map");
    }

    @VisibleForTesting
    String method(final Rule rule) {
        return rule.getCall().map(call -> Signatures.of(call.getMethod())).orElseGet(rule::getLabel);
    }

    @VisibleForTesting
    String quoted(final List<String> values) {
        return values.stream().map(value -> "'" + value + "'").collect(joining(" and "));
    }
}
