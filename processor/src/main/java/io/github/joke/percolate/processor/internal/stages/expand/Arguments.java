package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.Kind.INPUT;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;

// The arguments of a call that the parameters of the mapper method give by their names.
@RequiredArgsConstructor
class Arguments {

    private static final int ONE = 1;

    private final CallRules callRules;

    // The calls whose names are all names of the mapper method. Such a name is known on both sides.
    @VisibleForTesting
    List<Structure.Offer> candidates(final GoalKey goal, final List<Structure.Offer> calls) {
        return calls.stream()
                .filter(offer -> named(offer).allMatch(premise -> callRules
                        .missingArgument(goal, offer.getRule(), premise)
                        .isEmpty()))
                .collect(toUnmodifiableList());
    }

    // Java has no rule for methods that take different sets of arguments, because a Java call states its arguments.
    @VisibleForTesting
    boolean isMixed(final List<Structure.Offer> candidates) {
        return candidates.stream()
                        .map(offer -> signature(offer).keySet())
                        .distinct()
                        .count()
                > ONE;
    }

    // Whether each parameter takes its argument. The nullness of an argument selects no method: the selected one then
    // has the error.
    @VisibleForTesting
    boolean takes(final GoalKey goal, final Structure.Offer offer, final BiPredicate<TypeUse, TypeUse> takes) {
        return named(offer).allMatch(premise -> takes.test(argument(goal, premise), premise.getType()));
    }

    @VisibleForTesting
    TypeUse argument(final GoalKey goal, final Premise premise) {
        return goal.getInputs()
                .published(premise.getName())
                .map(Input::getType)
                .map(type -> requireNonNull(type).withNullness(NON_NULL))
                .orElseThrow();
    }

    // The types of the parameters that get their value by name, by these names.
    @VisibleForTesting
    Map<String, TypeMirror> signature(final Structure.Offer offer) {
        return named(offer)
                .collect(toMap(Premise::getName, premise -> premise.getType().getType()));
    }

    @VisibleForTesting
    Stream<Premise> named(final Structure.Offer offer) {
        return offer.getRule().getPremises().stream().filter(premise -> premise.getKind() == INPUT);
    }
}
